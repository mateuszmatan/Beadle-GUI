package com.bbh.itss.beadle.regression

import java.time.Instant

import static com.bbh.itss.beadle.support.ChangeFixtures.changeTaskJson
import static com.bbh.itss.beadle.support.ChangeFixtures.scheduleJson
import static com.bbh.itss.beadle.support.ChangeFixtures.secureCodingJson
import static com.bbh.itss.beadle.support.ChangeFixtures.tasksJson
import static com.bbh.itss.beadle.support.ChangeFixtures.templateJson
import static com.bbh.itss.beadle.support.StandInServices.RELEASE_APPROVERS
import static com.bbh.itss.beadle.support.StandInServices.TASK_APPROVERS
import static java.time.temporal.ChronoUnit.DAYS
import static java.time.temporal.ChronoUnit.MINUTES

class ChangeRegressionSpec extends ChangeRegressionSpecification {

    static final Map PRIVILEGED = ['privilegedAccess.required'     : true,
                                   'privilegedAccess.users'        : [[user: 'Ann Lee', account: 'adm_alee']],
                                   'privilegedAccess.actionDetails': 'Restart the services.']

    def "a product's change template is saved at the version it read and a stale save is refused 409"() {
        given:
        def created = createProduct(product(code: uniqueCode(), name: "Ledger ${uniqueCode()}", ownerTeam: 'Ledger Ops'))
        def path = "/api/products/$created.id/change-profile"

        when:
        def suggested = api.get(path)
        def saved = api.put(path, [version: null, template: templateJson(), tasks: tasksJson()], token)
        def changed = api.put(path, [version: 0, template: templateJson(PRIVILEGED + ['approvers.l1Manager': ' Emma Brooks ',
                jiraProjectKey: 'ledg', aiGeneratedCode: ' No ']), tasks: [[assignmentGroup: ' Service Desk ', shortDescription: ' Tell the users ',
                                                   description: ' Post the notice. ']]], token)
        def stale = api.put(path, [version: 0, template: templateJson(), tasks: tasksJson()], token)

        then:
        suggested.status == 200
        suggested.json.version == null
        suggested.json.template.assignmentGroup == 'Ledger Ops'
        saved.status == 200
        saved.json.version == 0
        saved.json.template == returned(templateJson())
        changed.status == 200
        changed.json.version == 1
        changed.json.template == returned(templateJson(PRIVILEGED + ['approvers.l1Manager': 'Emma Brooks',
                jiraProjectKey: 'LEDG', aiGeneratedCode: 'No']))
        changed.json.tasks*.subMap('assignmentGroup', 'shortDescription', 'description') ==
                [[assignmentGroup: 'Service Desk', shortDescription: 'Tell the users', description: 'Post the notice.']]
        stale.status == 409
        api.get(path).json == changed.json
        api.get('/api/change-profiles').json.find { it.productId == created.id } ==
                [productId: created.id, productName: created.name, version: 1, updatedAt: changed.json.updatedAt]
    }

    def "a change is previewed, created from a FixVersion's epics, gets its change tasks in ProTech and is listed for its business service"() {
        given:
        def created = createProduct(product(code: uniqueCode(), name: "Payments ${uniqueCode()}"))
        def key = 'PAY' + created.id
        api.put("/api/products/$created.id/change-profile", [template: templateJson(jiraProjectKey: key),
                                                             tasks: tasksJson()], token)

        when:
        def versions = api.get("/api/products/$created.id/jira/versions").json
        def fixVersion = versions[0].name
        def epics = api.get("/api/products/$created.id/jira/epics?fixVersion=${enc(fixVersion)}").json
        def stories = api.get("/api/products/$created.id/jira/stories?fixVersion=${enc(fixVersion)}" +
                "&epics=${epics*.key.join(',')}").json
        def request = change(created, fixVersion, epics*.key, stories*.key, [template: templateJson(PRIVILEGED +
                [jiraProjectKey: key, aiGeneratedCode: api.get('/api/lookups/ai-generated-code').json[1].value])])
        def preview = api.post('/api/changes/preview', request, token)

        then:
        versions*.name == ["$key 2.1", "$key 2.0"]*.toString()
        epics*.key == ["$key-11", "$key-12"]*.toString()
        stories*.epicKey == epics*.key
        preview.status == 200
        [preview.json.id, preview.json.number, preview.json.version] == [null, null, null]
        preview.json.subMap('state', 'businessServiceId', 'businessServiceName', 'openedBy', 'fixVersion', 'tasks') ==
                [state: 'DRAFT', businessServiceId: 3, businessServiceName: 'Corporate Technology', openedBy: SIGNED_IN,
                 fixVersion: fixVersion, tasks: []]
        key in api.get('/api/products/jira/projects').json*.key
        preview.json.shortDescription == "[Corporate Technology] $key project, Fix Version: $fixVersion"
        preview.json.description == (epics + [null] + stories).collect { it ? "$it.key $it.summary" : '' }.join('\n')

        when:
        def posted = api.post('/api/changes', request, token)
        def tasked = createTasks(posted.json as Map, [
                changeTaskJson(assignmentGroup: 'Release Management', application: 'Payments',
                        packages: 'payments-4.2.jar'),
                changeTaskJson(assignmentGroup: 'Service Desk', shortDescription: 'Tell the users')])

        then:
        posted.status == 201
        posted.header('Location') == "$api.baseUrl/api/changes/${posted.json.id}"
        posted.json.number ==~ /CHG\d{7}/
        posted.json.url == "https://protech.bbh.com/$posted.json.number"
        posted.json.shortDescription == preview.json.shortDescription
        posted.json.description == preview.json.description
        [posted.json.template, SERVICES.proTechChange(posted.json.number as String).template].every {
            it.aiGeneratedCode == 'Yes - less than 50%' && it.privilegedAccess == request.template.privilegedAccess
        }
        posted.json.epicKeys == epics*.key
        posted.json.storyKeys == stories*.key
        posted.json.workflow == [[state: 'DRAFT', enteredAt: posted.json.createdAt]]
        tasked.tasks*.number.every { it ==~ /CTASK\d{7}/ }
        tasked.tasks*.subMap('start', 'approval', 'approvers', 'state') ==
                [[start: START.plus(1, MINUTES).toString(), approval: 'NOT_APPROVED', approvers: RELEASE_APPROVERS,
                  state: 'OPEN'],
                 [start: null, approval: 'NOT_APPROVED', approvers: TASK_APPROVERS, state: 'OPEN']]
        tasked.tasks[0].details.subMap('platform', 'application', 'configurationItem') ==
                [platform: 'None', application: 'Payments', configurationItem: 'CertScanner']
        SERVICES.proTechChange(posted.json.number as String).tasks*.number == tasked.tasks*.number

        expect:
        api.get("/api/changes/$posted.json.id").json.findAll { it.key != 'syncedAt' } ==
                tasked.findAll { it.key != 'syncedAt' }
        api.get('/api/changes?businessServiceId=3').json.find { it.id == posted.json.id }.tasks == tasked.tasks
        !(posted.json.id in api.get('/api/changes?businessServiceId=4').json*.id)
    }

    def "a secure coding ticket is created in CyberTrack through Beadle-Internal and shown on the change"() {
        given:
        def created = create(createProduct(product(code: uniqueCode(), name: "Secure ${uniqueCode()}")))
        def request = [version: created.version, businessServiceId: created.businessServiceId, implementationDate: '10202026'] +
                secureCodingJson()

        when:
        def ticketed = api.post("/api/changes/$created.id/secure-coding", request, token)
        def sent = SERVICES.requests.findAll { it.path == '/api/internal/cybertrack/tickets' }.last()

        then:
        ticketed.status == 200
        def key = ticketed.json.template.secureCodingTicket as String
        key ==~ /SCP-\d+/
        ticketed.json.template.secureCoding == secureCodingJson()
        sent.json == [changeNumber: created.number, applicationName: created.productName,
                      implementationDate: '2026-10-20', inputs: secureCodingJson()]
        SERVICES.proTechChange(created.number as String).template.secureCodingTicket == key
        api.get("/api/changes/$created.id").json.template.secureCodingTicket == key

        when:
        def second = api.post("/api/changes/$created.id/secure-coding", request + [version: ticketed.json.version], token)

        then:
        second.status == 409
        second.json.detail == "$created.number already has the secure coding ticket $key"
    }

    def "its business service updates an open change and ProTech applies it"() {
        given:
        def created = create(createProduct(product(code: uniqueCode(), name: "Update ${uniqueCode()}")))
        def later = scheduleJson(START.plus(1, DAYS))
        def edit = editOf(created, [shortDescription: ' Renamed release ', schedule: later,
                                   template: created.template + [usersAffected: 'Ledger operators'],
                                   tasks: [created.tasks[0] + [details: created.tasks[0].details +
                                                                       [shortDescription: 'Deploy it all']],
                                           changeTaskJson(assignmentGroup: 'Service Desk',
                                                   shortDescription: 'Check the audit trail')]])

        when:
        def updated = api.put("/api/changes/$created.id", edit, token)

        then:
        updated.status == 200
        updated.json.shortDescription == 'Renamed release'
        updated.json.schedule == later
        updated.json.template.usersAffected == 'Ledger operators'
        updated.json.tasks*.details*.shortDescription == ['Deploy it all', 'Check the audit trail',
                                                          created.tasks[1].details.shortDescription]
        updated.json.tasks*.state == ['OPEN', 'OPEN', 'CANCELED']
        updated.json.tasks*.number == [created.tasks[0].number, updated.json.tasks[1].number, created.tasks[1].number]
        updated.json.update.subMap('status', 'businessServiceName', 'fields') ==
                [status: 'APPLIED', businessServiceName: 'Corporate Technology', fields: []]
        SERVICES.proTechChange(created.number as String).shortDescription == 'Renamed release'

        expect:
        api.get("/api/changes/$created.id").json.findAll { it.key != 'syncedAt' } ==
                updated.json.findAll { it.key != 'syncedAt' }
        api.put("/api/changes/$created.id", edit, token).status == 409
        api.put("/api/changes/$created.id", editOf(updated.json as Map, [businessServiceId: 4]), token).status == 403
    }

    def "the approvers who have not approved yet are reminded"() {
        given:
        def created = create(createProduct(product(code: uniqueCode(), name: "Remind ${uniqueCode()}")),
                [changeTaskJson(assignmentGroup: 'Release Management'), changeTaskJson(assignmentGroup: 'Service Desk')])
        SERVICES.proTechChange(created.number as String).approvals[0].state = 'APPROVED'

        when:
        def everyone = api.post("/api/changes/$created.id/reminders", [businessServiceId: 3], token)
        def one = api.post("/api/changes/$created.id/reminders", [businessServiceId: 3, task: created.tasks[1].number], token)

        then:
        everyone.status == 200
        everyone.json.approvals*.reminder*.sentTo == [null, ['Olivia Bennett'], ['James Carter'], ['Jane Smith']]
        everyone.json.tasks*.reminder*.sentTo == [RELEASE_APPROVERS, TASK_APPROVERS]
        one.status == 200
        Instant.parse(one.json.tasks[1].reminder.sentAt).isAfter(Instant.parse(everyone.json.tasks[1].reminder.sentAt))
        one.json.tasks[0].reminder == everyone.json.tasks[0].reminder
        api.get("/api/changes/$created.id").json.tasks*.reminder == one.json.tasks*.reminder
        api.post("/api/changes/$created.id/reminders", [businessServiceId: 3, approval: 'BUSINESS'], token).status == 409
    }

    private static Map returned(Map template) {
      template + [approvers: (template.approvers as Map) + [supportApprover: null]]
    }
}
