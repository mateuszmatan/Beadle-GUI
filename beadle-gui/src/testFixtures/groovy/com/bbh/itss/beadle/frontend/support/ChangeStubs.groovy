package com.bbh.itss.beadle.frontend.support

import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

import static com.bbh.itss.beadle.frontend.support.BeadleStubApi.SIGNED_IN_USER
import static com.bbh.itss.beadle.frontend.support.BeadleStubApi.fixture
import static com.bbh.itss.beadle.frontend.support.StubResponse.json
import static com.bbh.itss.beadle.frontend.support.StubResponse.problem
import static java.lang.String.format
import static java.time.Instant.parse
import static java.time.LocalDate.now
import static java.time.temporal.ChronoUnit.DAYS
import static java.time.temporal.ChronoUnit.HOURS
import static java.time.temporal.ChronoUnit.MINUTES
import static java.time.temporal.ChronoUnit.SECONDS

final class ChangeStubs {

    static final String STALE = 'The record was changed by someone else in the meantime. Reload it and apply your change again.'

    static final String NOT_APPLIED = 'A minute later ProTech still held its own values, so Beadle shows those.'

    static final List<String> SCHEDULE = ['installationStart', 'installationEnd', 'validationStart', 'validationEnd', 'firstUsage',
                                          'downtimeStart', 'downtimeEnd']

    static final List<String> EDITABLE = ['requestedFor', 'requestedBy', 'businessService', 'assignmentGroup', 'category',
                                          'assignedTo', 'release', 'configurationItem', 'incident', 'directBusinessService',
                                          'problem', 'affectedClients', 'usersAffected', 'aiGeneratedCode', 'approvers',
                                          'downtime', 'planning', 'privilegedAccess', 'riskAssessment', 'secureCodingTicket']

    static final int MAX_LOOKUPS = 20

    static final String RELEASE_MANAGEMENT = 'Release Management'

    static final List<String> SECURE_CODING = ['apoNumber', 'bitbucketUrl', 'artifactLink', 'qcApplicationLink']

    static final String LINK_MESSAGE = 'must be a link starting with https:// or http://'

    static final String DATE_MESSAGE = 'must be a date written MMDDYYYY, such as 10152026'

    static final Map CERT_SECURE_CODING = [apoNumber        : 'APO-31337',
                                           bitbucketUrl     : 'https://bitbucket.bbh.com/projects/CERT/repos/certscanner',
                                           artifactLink     : 'https://jenkins.bbh.com/job/CERT/job/certscanner-release/',
                                           qcApplicationLink: 'https://certscanner.qc.bbh.com']

    static final List<String> STATES = ['DRAFT', 'BUSINESS_APPROVAL', 'PRIMARY_APPROVAL', 'SECONDARY_APPROVAL', 'SUPPORT_APPROVAL',
                                        'CTASK_APPROVAL', 'ESCALATED_APPROVAL', 'IMPLEMENTATION', 'CLOSED']

    static final Map<String, List<String>> ROLES = [BUSINESS: ['businessApprover', 'BUSINESS_APPROVAL'],
                                                    L1      : ['l1Manager', 'PRIMARY_APPROVAL'],
                                                    L2      : ['l2Manager', 'SECONDARY_APPROVAL'],
                                                    SUPPORT : ['supportApprover', 'SUPPORT_APPROVAL']]

    static final Map<String, List<String>> GROUP_APPROVERS = ['Release Management'     : ['Rebecca Lawson', 'Thomas Ashby'],
                                                              'Technology Architecture': ['Daniel Foster', 'Priya Natarajan']]

    static final Map OPTIONS = fixture('change-options.json') as Map

    static final Map LOOKUPS = fixture('lookups.json') as Map

    static final Map PLANNING = [
            testSummary       : 'Unit, smoke, regression and performance tests and the security scans passed on QC.',
            implementationPlan: 'Work through the change tasks in the order listed.',
            validationPlan    : 'Run the smoke tests of the release pipeline against production and check the monitoring.',
            backoutPlan       : 'Redeploy the previous release from Nexus.',
            firstUsePlan      : 'The business owner confirms the first use of the release in production.']

    static final String ACTION_DETAILS = 'Restart the scanner service after the installation.'

    static final List<Map> JIRA_PROJECTS = [[key: 'CERT', name: 'CertScanner'], [key: 'PAYHUB', name: null]]

    static final Map NO_PRIVILEGED_ACCESS = [required: false, users: [], actionDetails: null]

    static final Map CERT_TEMPLATE = withRisk([
            jiraProjectKey   : 'CERT', requestedFor: null, requestedBy: null, businessService: null,
            assignmentGroup  : 'Technology Architecture', category: 'Application', assignedTo: null, type: 'STANDARD',
            release          : null, configurationItem: 'CertScanner', incident: null,
            directBusinessService: 'Certificate Management', problem: null, affectedClients: null, usersAffected: null,
            aiGeneratedCode  : null,
            approvers        : [businessApprover: 'Grace Turner', l1Manager: 'Olivia Bennett', l2Manager: 'James Carter',
                                supportApprover : 'Jane Smith'],
            downtime         : false, downtimeDuration: null,
            timing           : [installationStart: '18:00', installationHours: 2, validationHours: 1],
            planning         : PLANNING,
            privilegedAccess : NO_PRIVILEGED_ACCESS,
            riskAssessment   : [bbhWorkgroups: 'Single', changeComplexity: 'Simple', bbhUsers: '5-25',
                                validationComplexity: 'Simple', bbhApplications: 'Single',
                                backoutTesting: 'Less than 30 minutes', clientsOutsideBbh: 'No clients',
                                platformStatus: 'Existing', businessImpact: 'Low'],
            secureCodingTicket: null,
            secureCoding     : CERT_SECURE_CODING])

    static final List<Map> CERT_TASKS = [
            details(RELEASE_MANAGEMENT, 'Deploy CertScanner to production',
                    'Deploy the release of CertScanner with its deployment jobs.', [application: 'CertScanner']),
            details('Technology Architecture', 'Validate CertScanner in production',
                    'Run the smoke tests of CertScanner and confirm the release.')]

    static final List<Map> CERT_ISSUES = [
            issue('CERT-120', 'Expiry alerts for certificates', null, '4.2', 3),
            issue('CERT-121', 'E-mail the certificate owner', 'CERT-120', '4.2', 5),
            issue('CERT-122', 'Teams alert on expiry', 'CERT-120', '4.2', 8),
            issue('CERT-130', 'Audit trail of user actions', null, '4.3', 12),
            issue('CERT-131', 'Record each change with its user', 'CERT-130', '4.2', 14),
            issue('CERT-132', 'Export the audit trail', 'CERT-130', '4.3', 15),
            issue('CERT-140', 'Upgrade to Java 21', null, '4.1', 40)]

    static final String RELEASE_DATE = now().plusDays(14).toString()

    private ChangeStubs() {
    }

    static ProTech install(BeadleStubApi api) {
        def profiles = new ConcurrentHashMap<Integer, Map>([1: [version: 2, template: CERT_TEMPLATE, tasks: CERT_TASKS]])
        def protech = new ProTech()
        def projectOf = { RecordedRequest request, String id ->
            request.params().project ?: (profiles[id as int]?.template ?: suggested(id)).jiraProjectKey
        }

        api.get('/api/changes/integrations') {
            [jiraConnected: false, proTechConnected: false, cyberTrackConnected: false, internalReachable: true,
             proTechReachable: true]
        }
        api.get('/api/changes/options') { OPTIONS }
        api.get('/api/lookups/([^/]+)') { RecordedRequest request, List<String> kinds -> lookup(kinds[0], request.params().q) }
        api.get('/api/changes') { RecordedRequest request -> protech.list(request.params().businessServiceId) }
        api.get('/api/changes/(\\d+)') { RecordedRequest request, List<String> ids ->
            def found = protech.find(ids[0])
            found ? json(protech.read(found)) : problem(404, 'Not found', "Change ${ids[0]} does not exist")
        }
        api.on('PUT', '/api/changes/(\\d+)') { RecordedRequest request, List<String> ids ->
            def found = protech.find(ids[0])
            found ? protech.update(found, request.json() as Map) : problem(404, 'Not found', "Change ${ids[0]} does not exist")
        }
        api.get('/api/change-profiles') {
            profiles.collect { id, stored ->
                [productId: id, productName: product(id).name, version: stored.version, updatedAt: '2026-10-05T12:00:00Z']
            }.sort { it.productName }
        }
        api.get('/api/products/(\\d+)/change-profile') { RecordedRequest request, List<String> ids ->
            def stored = profiles[ids[0] as int]
            [productId: ids[0] as int, productName: product(ids[0]).name, version: stored?.version,
             updatedAt: stored ? '2026-10-05T12:00:00Z' : null, template: stored?.template ?: suggested(ids[0]),
             tasks    : stored?.tasks ?: suggestedTasks(ids[0])]
        }
        api.on('PUT', '/api/products/(\\d+)/change-profile') { RecordedRequest request, List<String> ids ->
            def stored = profiles[ids[0] as int]
            Map asked = request.json() as Map
            if (asked.version != stored?.version) {
                return problem(409, 'Conflict', STALE)
            }
            def saved = [version: stored ? stored.version + 1 : 0, template: withRisk(asked.template as Map), tasks: asked.tasks]
            profiles[ids[0] as int] = saved
            [productId: ids[0] as int, productName: product(ids[0]).name, updatedAt: '2026-10-07T09:00:00Z'] + saved
        }
        api.get('/api/products/jira/projects') { JIRA_PROJECTS }
        api.get('/api/products/(\\d+)/jira/versions') { RecordedRequest request, List<String> ids ->
            def project = projectOf(request, ids[0])
            [[name: "$project 4.2".toString(), released: false, releaseDate: RELEASE_DATE],
             [name: "$project 4.3".toString(), released: false, releaseDate: null],
             [name: "$project 4.1".toString(), released: true, releaseDate: now().minusDays(20).toString()]]
        }
        api.get('/api/products/(\\d+)/jira/epics') { RecordedRequest request, List<String> ids ->
            def fixVersion = request.params().fixVersion?.trim()
            if (!fixVersion) {
                return problem(400, 'Bad Request', 'fixVersion must not be blank')
            }
            def issues = issuesOf(projectOf(request, ids[0]))
            def carrying = issues.findAll { it.fixVersion == fixVersion }
            def epics = issues.findAll { it.epicKey == null && (it in carrying || carrying.any { story -> story.epicKey == it.key }) }
            epics.collect { jiraIssue(it) }
        }
        api.get('/api/products/(\\d+)/jira/stories') { RecordedRequest request, List<String> ids ->
            def epics = request.params().epics?.split(',') as List ?: []
            issuesOf(projectOf(request, ids[0]))
                    .findAll { it.epicKey in epics && it.fixVersion == request.params().fixVersion }
                    .collect { jiraIssue(it) }
        }
        api.on('POST', '/api/changes/preview') { RecordedRequest request -> draft(request.json() as Map) }
        api.on('POST', '/api/changes') { RecordedRequest request -> json(protech.create(request.json() as Map), 201) }
        api.on('POST', '/api/changes/(\\d+)/tasks') { RecordedRequest request, List<String> ids ->
            def found = protech.find(ids[0])
            found ? protech.createTasks(found, request.json() as Map) : problem(404, 'Not found', "Change ${ids[0]} does not exist")
        }
        api.on('POST', '/api/changes/(\\d+)/reminders') { RecordedRequest request, List<String> ids ->
            def found = protech.find(ids[0])
            found ? protech.remind(found, request.json() as Map) : problem(404, 'Not found', "Change ${ids[0]} does not exist")
        }
        api.on('POST', '/api/changes/(\\d+)/secure-coding') { RecordedRequest request, List<String> ids ->
            def found = protech.find(ids[0])
            found ? protech.createSecureCodingTicket(found, request.json() as Map)
                    : problem(404, 'Not found', "Change ${ids[0]} does not exist")
        }
        protech
    }

    static Map suggested(Object id) {
        def product = product(id)
        def letters = (product.code as String).replaceAll(/[^A-Z0-9]/, '')
        withRisk([jiraProjectKey    : letters.size() <= 6 ? letters : letters.take(4), requestedFor: null,
                  requestedBy       : null, businessService: null,
                  assignmentGroup   : product.ownerTeam ?: "$product.name Support", category: 'Application',
                  assignedTo        : null, type: 'STANDARD', release: null, configurationItem: product.name,
                  incident          : null, directBusinessService: null, problem: null, affectedClients: null,
                  usersAffected     : null, aiGeneratedCode: null,
                  approvers         : [businessApprover: null, l1Manager: null, l2Manager: null, supportApprover: null],
                  downtime          : false, downtimeDuration: null,
                  timing            : [installationStart: '18:00', installationHours: 2, validationHours: 1],
                  planning          : PLANNING, privilegedAccess: NO_PRIVILEGED_ACCESS,
                  riskAssessment    : (OPTIONS.risk as Map<String, List>).collectEntries { question, answers ->
                      [question, answers.first()]
                  },
                  secureCodingTicket: null,
                  secureCoding      : SECURE_CODING.collectEntries { [it, null] }])
    }

    static Map withRisk(Map template) {
        template + [risk: riskOf(template.riskAssessment as Map)]
    }

    static String riskOf(Map assessment) {
        def answers = (OPTIONS.risk as Map<String, List<String>>).findResults { question, options ->
            def at = options.indexOf(assessment?.get(question))
            at < 0 ? null : [at: at, last: options.size() - 1]
        }
        if (!answers) {
            return null
        }
        answers.any { it.at == it.last } ? 'High' : answers.any { it.at > 0 } ? 'Moderate' : 'Low'
    }

    static Object lookup(String kind, String query) {
        def entries = LOOKUPS[kind] as List<Map>
        if (entries == null) {
            return problem(404, 'Not found', "There is no lookup of $kind")
        }
        def text = query?.trim()?.toLowerCase() ?: ''
        entries.findAll { [it.value, it.detail].any { field -> field?.toString()?.toLowerCase()?.contains(text) } }
                .take(MAX_LOOKUPS)
    }

    static List<Map> suggestedTasks(Object id) {
        String name = product(id).name
        [details(RELEASE_MANAGEMENT, "Deploy $name to production".toString(),
                "Deploy the release of $name in the change window with its deployment jobs, ".toString() +
                        'then run the smoke tests of the release pipeline and record the result in this task.',
                [application: name]),
         details(suggested(id).assignmentGroup as String, "Validate $name in production".toString(),
                 "Run the post-install validation of $name: the smoke tests and the monitoring, ".toString() +
                         'then confirm the release with the business owner in this task.')]
    }

    static Map details(String group, String shortDescription, String description, Map more = [:]) {
        normalized([assignmentGroup : group, assignedTo: null, configurationItem: null, platform: null, application: null,
                    packages        : null, backoutPackages: null, importance: null, shortDescription: shortDescription,
                    description     : description, additionalComments: null] + more)
    }

    static Map normalized(Map details) {
        Map trimmed = details.collectEntries { key, value -> [key, value instanceof String ? (value.trim() ?: null) : value] }
        trimmed + (isRelease(trimmed)
                ? [platform  : trimmed.platform ?: 'None',
                   application: trimmed.platform == 'OpenShift' ? 'OCP' : trimmed.application, importance: null]
                : [platform: null, application: null, packages: null, backoutPackages: null,
                   importance: trimmed.importance ?: '3 - Moderate'])
    }

    static boolean isRelease(Map details) {
        (details.assignmentGroup as String)?.toLowerCase()?.contains(RELEASE_MANAGEMENT.toLowerCase()) ?: false
    }

    static String approvalOf(String state, String stage = 'CTASK_APPROVAL') {
        def reached = STATES.indexOf(state) <=> STATES.indexOf(stage)
        reached < 0 ? 'NOT_APPROVED' : reached == 0 ? 'REQUESTED' : 'APPROVED'
    }

    static List<Map> approvals(Map template, String state, List<Map> held = []) {
        ROLES.collect { role, keyAndStage ->
            [role    : role, approver: (template.approvers as Map)[keyAndStage[0]], state: approvalOf(state, keyAndStage[1]),
             reminder: held.find { it.role == role }?.reminder]
        }
    }

    static List<String> approversOf(Map details) {
        GROUP_APPROVERS[details.assignmentGroup] ?: ['Samuel Price']
    }

    static Map draft(Map asked) {
        def product = product(asked.productId)
        def template = asked.template as Map
        def issues = issuesOf(template.jiraProjectKey as String)
        def epics = issues.findAll { it.key in asked.epicKeys }
        def stories = issues.findAll { it.key in asked.storyKeys }
        def businessService = businessServiceName(product.businessServiceId)
        def requesting = template.businessService ?: businessService
        def project = JIRA_PROJECTS.find { it.key == template.jiraProjectKey }?.name ?: template.jiraProjectKey
        [id              : null, number: null, productId: product.id, productName: product.name,
         businessServiceId    : product.businessServiceId, businessServiceName: businessService,
         fixVersion      : asked.fixVersion, schedule: asked.schedule,
         shortDescription: "[$requesting] $project, Fix Version: $asked.fixVersion".toString(),
         description     : [epics, stories].findAll()
                 .collect { group -> group.collect { "$it.key $it.summary" }.join('\n') }.join('\n\n'),
         template        : withRisk(template + [secureCodingTicket: null,
                                                release     : template.release ?: asked.fixVersion,
                                                requestedFor: template.requestedFor ?: SIGNED_IN_USER,
                                                requestedBy : template.requestedBy ?: SIGNED_IN_USER,
                                                assignedTo  : template.assignedTo ?: SIGNED_IN_USER,
                                                businessService  : requesting]),
         epicKeys        : asked.epicKeys, storyKeys: asked.storyKeys,
         tasks           : [],
         url             : null, state: 'DRAFT', workflow: [], approvals: [], syncedAt: null, syncProblem: null, update: null,
         version         : null, editedVersion: null, createdAt: null, openedBy: SIGNED_IN_USER]
    }

    static List<String> unapplied(Map requested, Map held) {
        def differing = { List<String> keys, Map wanted, Map stored, Closure<Boolean> same ->
            keys.findAll { !same(wanted[it], stored[it]) }
        }
        def paths = differing(['shortDescription', 'description'], requested, held) { a, b -> a == b } +
                differing(SCHEDULE, requested.schedule as Map, held.schedule as Map) { a, b ->
                    a == b || (a && b && parse(a as String) == parse(b as String))
                }.collect { "schedule.$it".toString() } +
                differing(EDITABLE, requested.template as Map, held.template as Map) { a, b -> a == b }
                        .collect { "template.$it".toString() }
        texts(requested.tasks as List<Map>) == texts(held.tasks as List<Map>) ? paths : paths + 'tasks'
    }

    private static List<List> texts(List<Map> tasks) {
        tasks.findAll { it.state != 'CANCELED' }.collect { [it.details, it.start ? parse(it.start as String) : null] }
    }

    private static Map product(Object id) {
        (fixture('products.json') as List<Map>).find { it.id == id as int }
    }

    private static String businessServiceName(Object id) {
        (fixture('business-services.json') as List<Map>).find { it.id == id }?.name
    }

    private static List<Map> issuesOf(String project) {
        CERT_ISSUES.collect {
            it + [key        : it.key.replace('CERT', project), epicKey: it.epicKey?.replace('CERT', project),
                  fixVersion: "$project $it.fixVersion".toString()]
        }
    }

    private static Map jiraIssue(Map issue) {
        issue.subMap('key', 'summary', 'status', 'epicKey', 'updated')
    }

    private static Map task(String number, Map details, String start, String state, String approval, Map reminder = null) {
        def normal = normalized(details)
        [number  : number, details: normal, start: isRelease(normal) ? start : null, approval: approval,
         approvers: number ? approversOf(normal) : [], reminder: reminder, state: state]
    }

    private static Map plannedIn(Map change, Map details) {
        details + [configurationItem: details.configurationItem ?: (change.template as Map).configurationItem]
    }

    private static String earliest(Map schedule) {
        stamp(parse(schedule.installationStart as String).plus(1, MINUTES))
    }

    private static Map issue(String key, String summary, String epicKey, String fixVersion, int daysAgo) {
        [key       : key, summary: summary, status: daysAgo < 10 ? 'In Review' : 'Done', epicKey: epicKey,
         fixVersion: fixVersion, updated: now().minusDays(daysAgo).toString()]
    }

    private static String stamp(Instant time = Instant.now()) {
        time.truncatedTo(SECONDS).toString()
    }

    static final class ProTech {

        volatile boolean applying = true
        final List<Map> changes = new CopyOnWriteArrayList<Map>()
        final Map<Integer, List<Map>> canceling = new ConcurrentHashMap<>()
        final AtomicInteger changeNumbers = new AtomicInteger(31001)
        final AtomicInteger taskNumbers = new AtomicInteger(320000)
        final AtomicInteger secureCodingTickets = new AtomicInteger(4200)

        ProTech() {
            def at = Instant.now().truncatedTo(MINUTES)
            def today = at.truncatedTo(DAYS)
            changes << seed(1, 'CHG0030990', 1, 'CERT 4.0', at.minus(10, DAYS), today.minus(7, DAYS).plus(17, HOURS),
                    ['DRAFT', 'BUSINESS_APPROVAL', 'PRIMARY_APPROVAL', 'SECONDARY_APPROVAL', 'SUPPORT_APPROVAL', 'CTASK_APPROVAL',
                     'IMPLEMENTATION', 'CLOSED'], 'CLOSED', 6)
            changes << seed(2, 'CHG0030995', 1, 'CERT 4.1.1', at.minus(3, DAYS), at.minus(1, HOURS),
                    ['DRAFT', 'BUSINESS_APPROVAL', 'PRIMARY_APPROVAL', 'SECONDARY_APPROVAL', 'SUPPORT_APPROVAL', 'CTASK_APPROVAL',
                     'IMPLEMENTATION'], 'WORK_IN_PROGRESS', 5) + [update: [status       : 'NOT_APPLIED', requestedAt: stamp(at.minus(30, MINUTES)),
                                                      businessServiceName: 'Corporate Technology',
                                                      fields        : ['schedule.installationStart', 'schedule.installationEnd'],
                                                      message       : NOT_APPLIED, checkedAt: stamp(at.minus(29, MINUTES))]]
            changes << seed(3, 'CHG0031000', 2, 'PAYHUB 4.2', at.minus(30, MINUTES), at.plus(20, HOURS),
                    ['DRAFT', 'BUSINESS_APPROVAL', 'PRIMARY_APPROVAL', 'SECONDARY_APPROVAL', 'SUPPORT_APPROVAL', 'CTASK_APPROVAL',
                     'ESCALATED_APPROVAL'], 'OPEN', 4)
            changes << seed(4, 'CHG0031001', 1, 'CERT 4.1', at.minus(1, DAYS), today.plus(3, DAYS).plus(17, HOURS),
                    ['DRAFT', 'BUSINESS_APPROVAL', 'PRIMARY_APPROVAL', 'SECONDARY_APPROVAL'], 'OPEN', 3)
        }

        List<Map> list(String businessServiceId) {
            changes.findAll { !businessServiceId || it.businessServiceId == businessServiceId as int }
                    .collect { it.state == 'CLOSED' ? it : read(it) }
                    .sort { a, b -> b.id <=> a.id }
        }

        Map find(Object id) {
            changes.find { it.id == id as int }
        }

        Map read(Map change) {
            if (applying && (change.update as Map)?.status == 'PENDING') {
                change.tasks = (change.tasks as List<Map>).collect {
                    it.number ? it : it + [number   : format('CTASK%07d', taskNumbers.incrementAndGet()),
                                           approvers: approversOf(it.details as Map)]
                } + (canceling.remove(change.id as int) ?: [])
                change.update = (change.update as Map) + [status: 'APPLIED', fields: [], checkedAt: stamp()]
                change.version = (change.version as int) + 1
            }
            change.syncedAt = stamp()
            change
        }

        Object update(Map change, Map asked) {
            if (asked.version != null && (asked.version < change.editedVersion || asked.version > change.version)) {
                return problem(409, 'Conflict', STALE)
            }
            if (asked.businessServiceId != change.businessServiceId) {
                return problem(403, 'Forbidden', "Only $change.businessServiceName can change $change.number")
            }
            if ((change.update as Map)?.status == 'PENDING') {
                return problem(409, 'Conflict', "The last update of $change.number is still waiting for ProTech; " +
                        'change it again once ProTech has applied it')
            }
            if (change.state == 'CLOSED') {
                return problem(409, 'Conflict', "$change.number is closed in ProTech and can no longer be changed")
            }
            def held = change.tasks as List<Map>
            def numbers = (asked.tasks as List<Map>)*.number.findAll()
            def tasks = (asked.tasks as List<Map>).collect { wanted ->
                def kept = held.find { it.number && it.number == wanted.number }
                task(wanted.number as String, plannedIn(change, wanted.details as Map),
                        (wanted.start ?: earliest(asked.schedule as Map)) as String, kept?.state as String ?: 'OPEN',
                        kept?.approval as String ?: approvalOf(change.state as String), kept?.reminder as Map)
            }
            def requested = [shortDescription: asked.shortDescription, description: asked.description,
                             schedule        : asked.schedule,
                             template        : withRisk((asked.template as Map) +
                                     (change.template as Map).subMap('jiraProjectKey', 'type', 'timing', 'secureCoding') +
                             [release  : (asked.template as Map).release ?: change.fixVersion,
                             approvers : ((asked.template as Map).approvers as Map) +
                                     [supportApprover: ((change.template as Map).approvers as Map)?.supportApprover]]),
                             tasks           : tasks]
            def fields = unapplied(requested, change)
            canceling[change.id as int] = held.findAll { it.number && !(it.number in numbers) }.collect { it + [state: 'CANCELED'] }
            def version = (change.version as int) + 1
            change.putAll(requested + [update       : [status : 'PENDING', requestedAt: stamp(), businessServiceName: change.businessServiceName,
                                                       fields : fields, message: null, checkedAt: stamp()],
                                       version      : version, editedVersion: fields ? version : change.editedVersion,
                                       syncedAt     : stamp()])
            change
        }

        Object createTasks(Map change, Map asked) {
            if (asked.version != null && (asked.version < change.editedVersion || asked.version > change.version)) {
                return problem(409, 'Conflict', STALE)
            }
            if (asked.businessServiceId != change.businessServiceId) {
                return problem(403, 'Forbidden', "Only $change.businessServiceName can change $change.number")
            }
            if (change.state == 'CLOSED') {
                return problem(409, 'Conflict', "$change.number is closed in ProTech and can no longer be changed")
            }
            def held = change.tasks as List<Map>
            def first = (change.number as String).drop(3) as int
            def created = (asked.tasks as List<Map>).withIndex().collect { wanted, index ->
                task(format('CTASK%07d', first * 10 + held.size() + index + 1), plannedIn(change, wanted.details as Map),
                        (wanted.start ?: earliest(change.schedule as Map)) as String, 'OPEN',
                        approvalOf(change.state as String))
            }
            def version = (change.version as int) + 1
            change.putAll([tasks: held + created, version: version, editedVersion: version, syncedAt: stamp()])
            change
        }

        Object remind(Map change, Map asked) {
            if (asked.businessServiceId == null) {
                return problem(400, 'Validation failed', 'must not be null',
                        [problems: [[field: 'businessServiceId', message: 'must not be null']]])
            }
            if (asked.businessServiceId != change.businessServiceId) {
                return problem(403, 'Forbidden', "Only $change.businessServiceName can remind the approvers of $change.number")
            }
            if (change.state == 'CLOSED') {
                return problem(409, 'Conflict', "$change.number is closed in ProTech, so nobody is reminded to approve it")
            }
            def sentAt = stamp()
            def roles = (change.approvals as List<Map>).findAll {
                !asked.task && (!asked.approval || it.role == asked.approval) && it.state != 'APPROVED' && it.approver
            }*.role
            def numbers = (change.tasks as List<Map>).findAll {
                !asked.approval && (!asked.task || it.number == asked.task) && it.number && it.state != 'CANCELED' &&
                        it.approval != 'APPROVED' && it.approvers
            }*.number
            if (!roles && !numbers) {
                return problem(409, 'Conflict', "Nobody named on $change.number still has to approve it")
            }
            change.approvals = (change.approvals as List<Map>).collect {
                it.role in roles ? it + [reminder: [sentAt: sentAt, sentTo: [it.approver]]] : it
            }
            change.tasks = (change.tasks as List<Map>).collect {
                it.number in numbers ? it + [reminder: [sentAt: sentAt, sentTo: it.approvers]] : it
            }
            change.version = (change.version as int) + 1
            change.syncedAt = stamp()
            change
        }

        Object createSecureCodingTicket(Map change, Map asked) {
            if (asked.version != null && (asked.version < change.editedVersion || asked.version > change.version)) {
                return problem(409, 'Conflict', STALE)
            }
            if (asked.businessServiceId != change.businessServiceId) {
                return problem(403, 'Forbidden', "Only $change.businessServiceName can change $change.number")
            }
            def errors = (SECURE_CODING + 'implementationDate').findResults { String field ->
                String value = (asked[field] as String)?.trim()
                String message = !value ? 'is required'
                        : field == 'apoNumber' ? null
                        : field == 'implementationDate' ? (value ==~ /\d{8}/ ? null : DATE_MESSAGE)
                        : value ==~ /https?:\/\/\S+/ ? null : LINK_MESSAGE
                message ? [field: field, message: message] : null
            }
            if (errors) {
                return problem(400, 'Bad Request', errors.size() == 1 ? errors[0].message : "${errors.size()} fields are invalid",
                        [problems: errors])
            }
            if (change.state == 'CLOSED') {
                return problem(409, 'Conflict', "$change.number is closed in ProTech and can no longer be changed")
            }
            def template = change.template as Map
            if (template.secureCodingTicket) {
                return problem(409, 'Conflict', "$change.number already has the secure coding ticket $template.secureCodingTicket")
            }
            def ticket = "SCP-${secureCodingTickets.incrementAndGet()}".toString()
            def version = (change.version as int) + 1
            change.putAll([template: template + [secureCodingTicket: ticket,
                                                 secureCoding      : SECURE_CODING.collectEntries { [it, (asked[it] as String).trim()] }],
                           update  : [status : 'PENDING', requestedAt: stamp(), businessServiceName: change.businessServiceName,
                                      fields : [], message: null, checkedAt: stamp()],
                           version : version, syncedAt: stamp()])
            change
        }

        void advance(Object id, String state) {
            def change = find(id)
            change.tasks = (change.tasks as List<Map>).collect { it + [approval: approvalOf(state)] }
            change.approvals = approvals(change.template as Map, state, change.approvals as List<Map>)
            change.state = state
            change.workflow = (change.workflow as List<Map>) + [state: state, enteredAt: stamp()]
            change.version = (change.version as int) + 1
        }

        Map create(Map asked) {
            def number = "CHG00${changeNumbers.incrementAndGet()}".toString()
            def drafted = draft(asked)
            def createdAt = stamp()
            def change = drafted + [
                    id              : (changes*.id.max() as int) + 1, number: number, createdAt: createdAt,
                    shortDescription: asked.shortDescription ?: drafted.shortDescription,
                    description     : asked.description ?: drafted.description,
                    tasks           : [],
                    workflow        : [[state: 'DRAFT', enteredAt: createdAt]], approvals: approvals(drafted.template as Map, 'DRAFT'),
                    syncedAt        : createdAt, version: 0, editedVersion: 0]
            changes << change
            change
        }

        private static Map seed(int id, String number, int productId, String fixVersion, Instant createdAt, Instant start,
                                List<String> stages, String taskState, int version) {
            def product = product(productId)
            def template = productId == 1 ? CERT_TEMPLATE : suggested(productId)
            def project = template.jiraProjectKey
            def schedule = [installationStart: stamp(start), installationEnd: stamp(start.plus(2, HOURS)),
                            validationStart  : stamp(start.plus(2, HOURS)), validationEnd: stamp(start.plus(3, HOURS)),
                            firstUsage       : stamp(start.plus(3, HOURS)), downtimeStart: null, downtimeEnd: null]
            def texts = productId == 1 ? CERT_TASKS : suggestedTasks(productId)
            def drafted = draft([productId: product.id, fixVersion: fixVersion, epicKeys: ["$project-140".toString()],
                                 storyKeys: [], schedule: schedule, template: template])
            def entered = stages.withIndex().collect { stage, index ->
                [state    : stage,
                 enteredAt: stamp(stage == 'CLOSED' ? start.plus(3, HOURS) : createdAt.plus(2 * index, MINUTES))]
            }
            drafted + [id      : id, number: number, createdAt: stamp(createdAt), state: stages.last(), workflow: entered,
                       approvals: approvals(drafted.template as Map, stages.last()),
                       template: (drafted.template as Map) + [secureCodingTicket: id == 4 ? null : "SCP-${4100 + id}".toString()],
                       tasks   : texts.withIndex().collect { text, index ->
                           task(format('CTASK%07d', (number.drop(3) as int) * 10 + index + 1), plannedIn(drafted, text),
                                   earliest(schedule), taskState, approvalOf(stages.last()))
                       },
                       syncedAt: stamp(createdAt), version: version, editedVersion: version]
        }
    }
}
