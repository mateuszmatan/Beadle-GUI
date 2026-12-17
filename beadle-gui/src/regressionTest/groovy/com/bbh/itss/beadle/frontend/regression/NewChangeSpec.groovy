package com.bbh.itss.beadle.frontend.regression

import com.bbh.itss.beadle.frontend.support.BeadleSpecification
import com.microsoft.playwright.Locator

import static com.bbh.itss.beadle.frontend.support.ChangeStubs.ACTION_DETAILS
import static com.bbh.itss.beadle.frontend.support.ChangeStubs.CERT_SECURE_CODING
import static com.bbh.itss.beadle.frontend.support.ChangeStubs.CERT_TASKS
import static com.bbh.itss.beadle.frontend.support.ChangeStubs.PLANNING
import static com.bbh.itss.beadle.frontend.support.ChangeStubs.RELEASE_DATE
import static com.bbh.itss.beadle.frontend.support.ChangeStubs.details
import static com.bbh.itss.beadle.frontend.support.BeadleStubApi.SIGNED_IN_USER
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat
import static com.microsoft.playwright.options.AriaRole.OPTION
import static java.time.LocalDate.now
import static java.time.LocalDate.parse
import static java.time.format.DateTimeFormatter.ofPattern

class NewChangeSpec extends BeadleSpecification {

    static final List<String> STEPS = ['Request data', 'Jira', 'Approval', 'Schedule', 'Planning', 'Privileged access',
                                       'Risk assessment', 'Review', 'Change tasks', 'Secure coding', 'Summary']

    static final List<String> REQUEST_FIELDS = ['Your business service', 'Product', 'Opened by', 'Requested for', 'Requested by',
                                                'Business service', 'Assignment group', 'Category', 'Assigned to', 'Type',
                                                'Release', 'Affected CI', 'Problem', 'AI generated code', 'Affected clients',
                                                'Users affected']

    static final List<String> NOT_REVIEWED = ['Change number', 'Approval', 'State', 'Product', 'Business service of the product',
                                              'Incident', 'Direct business service', 'Risk']

    static final String DESCRIPTION = 'CERT-120 Expiry alerts for certificates\n\nCERT-121 E-mail the certificate owner\n' +
            'CERT-122 Teams alert on expiry'

    static final String IMPLEMENTATION_DATE = parse(RELEASE_DATE).format(ofPattern('MMddyyyy'))

    def "a release manager creates a ProTech change section by section, with the lookups, the downtime window and the risk lists, then creates its change tasks and its secure coding ticket"() {
        when:
        open('/')
        menuLink('New Change').click()
        page.waitForURL('**/new-change')

        then:
        assertThat(page.locator('h1')).hasText('New Change')
        assertThat(page.locator('.page-header .page-description'))
                .hasText('Create a new change in guided steps. Some fields are pre-filled based on the selected product template. Review default values, adjust anything if needed, and complete any missing fields.')
        assertThat(page.locator('beadle-integration-note strong')).hasText('Demo mode.')
        assertThat(page.locator('beadle-integration-note')).containsText('Jira and ProTech are not connected yet')
        assertThat(step().locator('.step-count')).hasText('Step 1 of 8')

        when:
        button('Next: Jira', true).click()

        then:
        assertThat(page.locator('.step-bar .step-label')).hasText(STEPS.take(8) as String[])
        assertThat(step().locator('h2')).hasText('Request details')
        assertThat(choiceError()).hasText('Choose the product')

        when:
        choose(step(), 'Your business service', 'Corporate Technology')
        choose(step(), 'Product', 'CertScanner')

        then:
        assertThat(step().locator('beadle-label')).hasText(REQUEST_FIELDS as String[])
        assertThat(step().locator('beadle-hint')).hasText(['1 product in the business service'] as String[])
        hasValues(step(), ['Opened by'       : SIGNED_IN_USER, 'Requested for': SIGNED_IN_USER, 'Requested by': SIGNED_IN_USER,
                           'Assigned to'     : SIGNED_IN_USER, 'Business service': 'Corporate Technology',
                           'Assignment group': 'Technology Architecture', 'Release': '', 'Affected CI': 'CertScanner',
                           'Affected clients': ''])
        assertThat(input(step(), 'Opened by')).not().isEditable()
        assertThat(selected(step(), 'Category')).hasText('Application')
        assertThat(selected(step(), 'Type')).hasText('Standard')
        assertThat(select(step(), 'AI generated code').locator('option'))
                .hasText(['', 'No', 'Yes - less than 50%', 'Yes - 50% or more'] as String[])
        assertThat(selected(step(), 'AI generated code')).hasText('')
        assertThat(step().locator('.defaults-note')).hasCount(0)
        awaitRequest('GET', '/api/lookups/ai-generated-code').params() == [:]

        when:
        choose(step(), 'AI generated code', 'Yes - less than 50%')
        input(step(), 'Affected CI').fill('Cert')
        lookUp(step(), 'Affected CI', 'cert', 'CertScanner')
        buttonIn(step(), 'Find Affected clients').click()

        then:
        assertThat(dialog().locator('h2')).hasText('Find Affected clients')
        assertThat(found()).hasText(['Alder Ridge Pension Fund', 'Aurora Global Equity Fund', 'Bluewater Insurance Group',
                                     'Kestrel Sovereign Wealth Fund', 'Northwind Family Office'] as String[])

        when:
        input(dialog(), 'Search').fill('fund')

        then:
        assertThat(found()).hasText(['Alder Ridge Pension Fund', 'Aurora Global Equity Fund', 'Kestrel Sovereign Wealth Fund'] as String[])
        awaitRequest('GET', '/api/lookups/clients', 2).params() == [q: 'fund']

        when:
        holding(dialog().locator('.results button'), ".value:text-is('Aurora Global Equity Fund')").click()
        buttonIn(step(), 'Find Affected clients').click()
        input(dialog(), 'Search').fill('kestrel')

        then:
        assertThat(found()).hasText(['Kestrel Sovereign Wealth Fund'] as String[])

        when:
        input(dialog(), 'Search').press('Enter')

        then:
        assertThat(input(step(), 'Affected clients')).hasValue('Aurora Global Equity Fund, Kestrel Sovereign Wealth Fund')

        when:
        button('Next: Jira', true).click()
        button('Next: Approval', true).click()

        then:
        assertThat(currentStep()).hasText('Jira')
        assertThat(choiceError()).hasText('Enter the Fix Version of the release')
        assertThat(input(step(), 'Jira project')).hasValue('CERT')
        assertThat(input(step(), 'Jira project')).not().isEditable()

        when:
        select(step(), 'Fix Version').click()

        then:
        assertThat(page.getByRole(OPTION)).hasText(["CERT 4.2 · unreleased · $RELEASE_DATE", 'CERT 4.3 · unreleased',
                                                    "CERT 4.1 · released · ${now().minusDays(20)}"] as String[])

        when:
        page.getByRole(OPTION).first().click()

        then:
        assertThat(select(step(), 'Fix Version')).hasValue('CERT 4.2')
        assertThat(step().locator('.issues .key')).hasText(['CERT-120', 'CERT-130'] as String[])
        awaitRequest('GET', '/api/products/1/jira/epics').params() == [fixVersion: 'CERT 4.2']
        awaitRequest('GET', '/api/products/1/jira/versions').params() == [:]

        when:
        checkbox(step(), 'CERT-120').check()

        then:
        assertThat(step().locator('.story-group h4')).hasText('CERT-120 Expiry alerts for certificates')
        assertThat(step().locator('.story-group div'))
                .hasText(["CERT-121 E-mail the certificate owner · In Review · updated ${now().minusDays(5)}",
                          "CERT-122 Teams alert on expiry · In Review · updated ${now().minusDays(8)}"] as String[])
        awaitRequest('GET', '/api/products/1/jira/stories').params() == [fixVersion: 'CERT 4.2', epics: 'CERT-120']
        hasValues(texts(), ['Short description': '[Corporate Technology] CertScanner, Fix Version: CERT 4.2',
                            'Description'      : DESCRIPTION])
        assertThat(texts().locator('button')).hasCount(0)

        when:
        fillIn(texts(), ['Short description': 'CertScanner 4.2 release', 'Description': 'The expiry alerts.'])

        then:
        assertThat(texts().locator('button.btn-outline-primary'))
                .hasText(['Regenerate short description', 'Regenerate description'] as String[])

        when:
        buttonIn(texts(), 'Regenerate description').click()

        then:
        assertThat(input(texts(), 'Description')).hasValue(DESCRIPTION)
        assertThat(texts().locator('button')).hasText(['Regenerate short description'] as String[])

        when:
        button('Next: Approval', true).click()

        then:
        assertThat(currentStep()).hasText('Approval')
        assertThat(step().locator('h2')).hasText('Approval and notification')
        assertThat(step().locator('.step-count')).hasText('Step 3 of 8')
        hasValues(step(), ['Business approver': 'Grace Turner', 'Level 1 manager': 'Olivia Bennett',
                           'Level 2 manager': 'James Carter'])

        when:
        lookUp(step(), 'Level 2 manager', 'hay', 'William Hayes')
        button('Next: Schedule', true).click()

        then:
        assertThat(currentStep()).hasText('Schedule')
        hasValues(step(), ['Installation start'           : "${RELEASE_DATE}T18:00", 'Installation hours': '2',
                           'Post-install validation start': "${RELEASE_DATE}T20:00", 'Validation hours': '1',
                           'First use'                    : "${RELEASE_DATE}T21:00"])
        assertThat(hintOf(step(), 'Installation hours')).hasText(~/^Until .+, 20:00$/)
        assertThat(selected(step(), 'Downtime')).hasText('No')
        assertThat(input(step(), 'Downtime start')).hasCount(0)
        assertThat(step().locator('beadle-change-schedule .note')).hasText('Times are in your time zone, UTC.')

        when:
        choose(step(), 'Downtime', 'Yes')

        then:
        hasValues(step(), ['Downtime start': "${RELEASE_DATE}T18:00", 'Downtime hours': '1'])

        when:
        fillIn(step(), ['Downtime hours': '1.5', 'First use': "${nextDay()}T08:00"])

        then:
        assertThat(hintOf(step(), 'Downtime hours')).hasText(~/^Until .+, 19:30$/)

        when:
        button('Next: Planning', true).click()

        then:
        assertThat(currentStep()).hasText('Planning')
        hasValues(step(), ['Test summary': PLANNING.testSummary, 'Backout plan': PLANNING.backoutPlan])

        when:
        input(step(), 'Backout plan').fill('')
        button('Next: Privileged access', true).click()

        then:
        assertThat(currentStep()).hasText('Planning')
        assertThat(errorOf(step(), 'Backout plan')).hasText('Required')
        assertThat(choiceError()).hasText('Some fields need your attention.')

        when:
        input(step(), 'Backout plan').fill('Redeploy CERT 4.1 from Nexus.')
        button('Next: Privileged access', true).click()

        then:
        assertThat(currentStep()).hasText('Privileged access')
        assertThat(step().locator('.lead')).hasCount(0)
        assertThat(selected(step(), 'How many privileged accounts')).hasText('None')
        assertThat(step().locator('beadle-label')).hasText(['How many privileged accounts'] as String[])

        when:
        choose(step(), 'How many privileged accounts', '1')
        button('Next: Risk assessment', true).click()

        then:
        assertThat(step().locator('.accounts beadle-label'))
                .hasText(['Person 1', 'Privileged access 1', 'Action details'] as String[])
        hasErrors(step(), ['Person 1': 'Required', 'Privileged access 1': 'Required'])

        when:
        lookUp(step(), 'Person 1', 'jane', 'Jane Smith')
        fillIn(step(), ['Privileged access 1': 'adm_jsmith', 'Action details': ACTION_DETAILS])
        button('Next: Risk assessment', true).click()

        then:
        assertThat(currentStep()).hasText('Risk assessment')
        assertThat(selected(step(), 'Number of BBH users impacted')).hasText('5-25')
        assertThat(selected(step(), 'Business impact')).hasText('Low')

        when:
        select(step(), 'Business impact').click()

        then:
        assertThat(select(step(), 'Business impact').locator('option')).hasText(['None', 'Low', 'Medium', 'High'] as String[])

        when:
        choose(step(), 'Business impact', 'High')
        button('Next: Review', true).click()

        then:
        assertThat(currentStep()).hasText('Review')
        assertThat(step().locator('h2')).hasText('Review')
        assertThat(step().locator('.lead')).hasText('Verify each value, then create a change in ServiceNow. In the next steps, ' +
                'you will be able to add tasks associated with the change and create a ticket in the CyberTrack system.')
        assertThat(review('Short description')).hasText('CertScanner 4.2 release')
        assertThat(review('Description')).hasText(DESCRIPTION)
        assertThat(step().locator('input, textarea')).hasCount(0)
        assertThat(step().locator('beadle-change-summary h3')).hasText(['Request details', 'Jira', 'Schedule',
                                                                    'Approval and notification', 'Risk assessment',
                                                                    'Privileged access', 'Planning'] as String[])
        NOT_REVIEWED.each { assertThat(review(it)).hasCount(0) }
        assertThat(review('Opened by')).hasText(SIGNED_IN_USER)
        assertThat(review('Release')).hasText('CERT 4.2')
        assertThat(review('AI generated code')).hasText('Yes - less than 50%')
        assertThat(review('Affected clients')).hasText('Aurora Global Equity Fund, Kestrel Sovereign Wealth Fund')
        assertThat(review('Level 2 manager')).hasText('William Hayes')
        assertThat(review('Business impact')).hasText('High')
        assertThat(review('Jane Smith')).hasText('adm_jsmith')
        assertThat(review('Action details')).hasText(ACTION_DETAILS)
        assertThat(review('Downtime')).hasText(~/, 18:00 to 19:30$/)
        with(reviewed()) {
            fixVersion == 'CERT 4.2'
            schedule == [installationStart: "${RELEASE_DATE}T18:00:00.000Z".toString(),
                         installationEnd  : "${RELEASE_DATE}T20:00:00.000Z".toString(),
                         validationStart  : "${RELEASE_DATE}T20:00:00.000Z".toString(),
                         validationEnd    : "${RELEASE_DATE}T21:00:00.000Z".toString(),
                         firstUsage       : "${nextDay()}T08:00:00.000Z".toString(),
                         downtimeStart    : "${RELEASE_DATE}T18:00:00.000Z".toString(),
                         downtimeEnd      : "${RELEASE_DATE}T19:30:00.000Z".toString()]
            template.requestedFor == SIGNED_IN_USER
            template.businessService == 'Corporate Technology'
            template.release == 'CERT 4.2'
            template.configurationItem == 'CertScanner'
            template.directBusinessService == 'Certificate Management'
            template.incident == null
            template.aiGeneratedCode == 'Yes - less than 50%'
            template.affectedClients == 'Aurora Global Equity Fund, Kestrel Sovereign Wealth Fund'
            template.risk == null
            template.approvers == [businessApprover: 'Grace Turner', l1Manager: 'Olivia Bennett', l2Manager: 'William Hayes']
            template.downtime
            template.planning.backoutPlan == 'Redeploy CERT 4.1 from Nexus.'
            template.privilegedAccess == [required: true, users: [[user: 'Jane Smith', account: 'adm_jsmith']],
                                          actionDetails: ACTION_DETAILS]
            template.riskAssessment.businessImpact == 'High'
            template.secureCodingTicket == null
            template.secureCoding == CERT_SECURE_CODING
            !containsKey('tasks')
        }

        when:
        button('Create change in Service Now', true).click()

        then:
        assertThat(currentStep()).hasText('Change tasks')
        assertThat(page.locator('.step-bar .step-label')).hasText(STEPS.take(10) as String[])
        assertThat(step().locator('.step-count')).hasText('Step 9 of 10')
        assertThat(step().locator('h2')).hasText('Change tasks of CHG0031002')
        assertThat(step().locator('.created-note')).hasText('CHG0031002 has been created in ProTech. Add its change tasks next.')
        assertThat(stepButton('Review')).isDisabled()
        assertThat(button('Back', true)).hasCount(0)
        assertThat(button('Add change tasks later', true)).isVisible()
        assertThat(taskRows().locator('.kind')).hasText(['Release Management', 'Change task'] as String[])
        assertThat(taskRows().locator('.chip')).hasCount(0)
        assertThat(taskRows().nth(0).locator('beadle-label')).hasText(RELEASE_TASK_FIELDS as String[])
        assertThat(taskRows().nth(1).locator('beadle-label')).hasText(OTHER_TASK_FIELDS as String[])
        hasValues(taskRows().nth(0), ['Number'            : '', 'Change number': 'CHG0031002', 'Assignment group': 'Release Management',
                                      'Affected CI'       : 'CertScanner', 'Approval': 'Not Approved',
                                      'Installation start': "${RELEASE_DATE}T18:00", 'Installation end': "${RELEASE_DATE}T20:00",
                                      'Task start'        : "${RELEASE_DATE}T18:01", 'Application': 'CertScanner',
                                      'Short description' : CERT_TASKS[0].shortDescription])
        assertThat(input(taskRows().nth(0), 'Number')).hasAttribute('placeholder', 'Given by ProTech when created')
        assertThat(input(taskRows().nth(0), 'Number')).isDisabled()
        assertThat(input(taskRows().nth(0), 'Installation start')).isDisabled()
        assertThat(selected(taskRows().nth(0), 'Platform')).hasText('None')
        assertThat(hintOf(taskRows().nth(0), 'Application')).hasText('OCP when the platform is OpenShift')
        hasValues(taskRows().nth(1), ['Assignment group': 'Technology Architecture', 'Affected CI': 'CertScanner',
                                      'Description'     : CERT_TASKS[1].description])
        assertThat(selected(taskRows().nth(1), 'Importance')).hasText('3 - Moderate')
        with(awaitRequest('POST', '/api/changes').json()) {
            productId == 1
            !containsKey('tasks')
            fixVersion == 'CERT 4.2'
            epicKeys == ['CERT-120']
            storyKeys == ['CERT-121', 'CERT-122']
            shortDescription == 'CertScanner 4.2 release'
            description == NewChangeSpec.DESCRIPTION
            schedule.downtimeEnd == "${RELEASE_DATE}T19:30:00.000Z"
            template.aiGeneratedCode == 'Yes - less than 50%'
            template.privilegedAccess.actionDetails == ACTION_DETAILS
            template.secureCodingTicket == null
            template.secureCoding == CERT_SECURE_CODING
        }

        when:
        choose(taskRows().nth(0), 'Platform', 'OpenShift')
        input(taskRows().nth(0), 'Task start').fill("${RELEASE_DATE}T18:00")
        button('Add change task', true).click()
        lookUp(taskRows().nth(2), 'Assignment group', 'cloud', 'Cloud Engineering')
        lookUp(taskRows().nth(2), 'Assigned to', 'jane', 'Jane Smith')
        choose(taskRows().nth(2), 'Importance', '2 - High')
        input(taskRows().nth(2), 'Short description').fill('Run the database scripts')
        button('Remove change task 2', true).click()
        button('Create change tasks in ProTech', true).click()

        then:
        assertThat(currentStep()).hasText('Change tasks')
        assertThat(input(taskRows().nth(0), 'Application')).hasValue('OCP')
        assertThat(input(taskRows().nth(0), 'Application')).isDisabled()
        assertThat(errorOf(taskRows().nth(0), 'Task start')).hasText('At least a minute after the installation start')
        assertThat(taskRows().nth(1).locator('beadle-label')).hasText(OTHER_TASK_FIELDS as String[])
        hasValues(taskRows().nth(1), ['Number': '', 'Change number': 'CHG0031002', 'Approval': 'Not Approved', 'Affected CI': ''])
        assertThat(hintOf(taskRows().nth(1), 'Affected CI')).hasText('The application; if left empty: the Affected CI of the change')
        assertThat(errorOf(taskRows().nth(1), 'Description')).hasText('Required')
        assertThat(choiceError()).hasText('Check the change tasks')
        api.requests('POST', '/api/changes/5/tasks').isEmpty()

        when:
        input(taskRows().nth(0), 'Task start').fill("${RELEASE_DATE}T20:01")

        then:
        assertThat(errorOf(taskRows().nth(0), 'Task start')).hasText('Not after the installation end')

        when:
        input(taskRows().nth(0), 'Task start').fill('')

        then:
        assertThat(errorOf(taskRows().nth(0), 'Task start')).hasText('Choose when the task starts')

        when:
        input(taskRows().nth(0), 'Task start').fill("${RELEASE_DATE}T18:30")
        input(taskRows().nth(1), 'Description').fill('Run the Liquibase changesets of CertScanner.')
        button('Create change tasks in ProTech', true).click()

        then:
        assertThat(currentStep()).hasText('Secure coding')
        assertThat(step().locator('h2')).hasText('Secure coding ticket of CHG0031002')
        assertThat(step().locator('.step-count')).hasText('Step 10 of 10')
        hasValues(step(), ['APO number'               : CERT_SECURE_CODING.apoNumber, 'Implementation date': IMPLEMENTATION_DATE,
                           'Bitbucket URL'            : CERT_SECURE_CODING.bitbucketUrl,
                           'Artifact link'            : CERT_SECURE_CODING.artifactLink,
                           'QC application link'      : CERT_SECURE_CODING.qcApplicationLink,
                           'Ticket name in CyberTrack': "APO-31337_CertScanner-$IMPLEMENTATION_DATE".toString()])
        assertThat(input(step(), 'Implementation date')).not().isEditable()
        assertThat(button('Create ticket later', true)).isVisible()
        with(awaitRequest('POST', '/api/changes/5/tasks').json()) {
            version == 0
            businessServiceId == 3
            tasks == [[number : null, start: "${RELEASE_DATE}T18:30:00.000Z".toString(),
                       details: CERT_TASKS[0] + [configurationItem: 'CertScanner', platform: 'OpenShift', application: 'OCP']],
                      [number : null, start: null,
                       details: details('Cloud Engineering', 'Run the database scripts', 'Run the Liquibase changesets of CertScanner.',
                               [assignedTo: 'Jane Smith', importance: '2 - High'])]]
        }

        when:
        input(step(), 'APO number').fill(' ')
        button('Create secure coding ticket in CyberTrack', true).click()

        then:
        assertThat(errorOf(step(), 'APO number')).hasText('Required')
        assertThat(choiceError()).hasText('Some fields need your attention.')
        assertThat(input(step(), 'Ticket name in CyberTrack')).hasValue("APO-ID_CertScanner-$IMPLEMENTATION_DATE".toString())
        api.requests('POST', '/api/changes/5/secure-coding').isEmpty()

        when:
        input(step(), 'APO number').fill('APO-24680')
        input(step(), 'QC application link').fill('https://certscanner-qc.bbh.com')
        button('Create secure coding ticket in CyberTrack', true).click()

        then:
        assertThat(step().locator('h2')).hasText('CHG0031002 has been created')
        assertThat(currentStep()).hasText('Summary')
        assertThat(step().locator('.step-count')).hasText('Step 11 of 11')
        hasValues(step(), ['Change number': 'CHG0031002', 'Secure coding ticket number': 'SCP-4201'])
        assertThat(step().locator('.review-list li')).hasText(['CTASK0310021 · Deploy CertScanner to production · Release Management',
                                                               'CTASK0310022 · Run the database scripts · Cloud Engineering'] as String[])
        assertThat(step().locator('.next-steps')).containsText('Grace Turner, Olivia Bennett, William Hayes approve the change in ' +
                'ProTech. Then the approvers of each change task approve it, and the change goes In Progress once every ' +
                'change task is approved.')
        assertThat(step().locator('.next-steps a')).hasText(['CHG0031002', 'Changes'] as String[])
        assertThat(step().locator('.next-steps a').first()).hasAttribute('href', '/changes/5')
        awaitRequest('POST', '/api/changes/5/secure-coding').json() == [version          : 1, businessServiceId: 3, apoNumber: 'APO-24680',
                                                                        implementationDate: IMPLEMENTATION_DATE,
                                                                        bitbucketUrl     : CERT_SECURE_CODING.bitbucketUrl,
                                                                        artifactLink     : CERT_SECURE_CODING.artifactLink,
                                                                        qcApplicationLink: 'https://certscanner-qc.bbh.com']

        when:
        link('Open change', true).click()

        then:
        page.waitForURL('**/changes/5')
        assertThat(page.locator('h1')).hasText('CHG0031002')
        assertThat(taskRows().locator('.kind')).hasText(['Release Management', 'Change task'] as String[])
        assertThat(taskRows().locator('.task-head .muted')).hasText(['Not started; not approved yet.',
                                                                    'Not started; not approved yet.'] as String[])
        assertThat(taskRows().nth(0).locator('beadle-label')).hasText(RELEASE_TASK_FIELDS as String[])
        assertThat(taskRows().locator('.chip')).hasText(['Open', 'Open'] as String[])
        assertThat(taskRows().locator('beadle-hint')).hasCount(0)
        hasValues(taskRows().nth(0), ['Number'           : 'CTASK0310021', 'Change number': 'CHG0031002',
                                      'Task start'       : "${RELEASE_DATE}T18:30".toString(), 'Affected CI': 'CertScanner',
                                      'Application'      : 'OCP',
                                      'Short description': CERT_TASKS[0].shortDescription])
        assertThat(selected(taskRows().nth(0), 'Platform')).hasText('OpenShift')
        assertThat(input(taskRows().nth(0), 'Packages')).isDisabled()
        hasValues(taskRows().nth(1), ['Number'     : 'CTASK0310022', 'Assignment group': 'Cloud Engineering', 'Assigned to': 'Jane Smith',
                                      'Affected CI': 'CertScanner'])
        assertThat(selected(taskRows().nth(1), 'Importance')).hasText('2 - High')
        assertThat(taskRows().locator('button')).hasCount(0)
        assertThat(page.locator('.secure-coding-missing')).hasCount(0)
        assertThat(page.locator('beadle-workflow-progress li[aria-current=step]')).containsText('Draft')
        assertThat(term(summary(), 'Change number')).hasText('CHG0031002')
        assertThat(term(summary(), 'Opened by')).hasText(SIGNED_IN_USER)
        assertThat(term(summary(), 'AI generated code')).hasText('Yes - less than 50%')
        assertThat(term(summary(), 'Risk')).hasText('High')
        assertThat(term(summary(), 'Jane Smith')).hasText('adm_jsmith')
        assertThat(term(summary(), 'Action details')).hasText(ACTION_DETAILS)
        assertThat(term(summary(), 'Fix Version')).hasText('CERT 4.2')
        assertThat(term(summary(), 'Downtime')).hasText(~/, 18:00 to 19:30$/)
        assertThat(term(summary(), 'Secure coding ticket number')).hasText('SCP-4201')
        assertThat(term(summary(), 'APO number')).hasText('APO-24680')
        ownErrors().isEmpty()
    }

    Locator step() {
        page.locator('section.step')
    }

    Locator texts() {
        step().locator('.texts')
    }

    Map reviewed() {
        assertThat(summary()).isVisible()
        api.requests('POST', '/api/changes/preview').last().json() as Map
    }

    Locator currentStep() {
        page.locator('.step-bar .current .step-label')
    }

    Locator stepButton(String label) {
        holdingText(page.locator('.step-bar button'), label)
    }

    Locator choiceError() {
        step().locator('.choice-error')
    }

    Locator review(String label) {
        term(step(), label)
    }

    static String nextDay() {
        parse(RELEASE_DATE).plusDays(1).toString()
    }
}
