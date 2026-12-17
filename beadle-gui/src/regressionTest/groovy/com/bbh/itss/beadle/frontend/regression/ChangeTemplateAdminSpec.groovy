package com.bbh.itss.beadle.frontend.regression

import com.bbh.itss.beadle.frontend.support.BeadleSpecification
import com.microsoft.playwright.Locator
import com.microsoft.playwright.Page

import static com.bbh.itss.beadle.frontend.support.ChangeStubs.ACTION_DETAILS
import static com.bbh.itss.beadle.frontend.support.ChangeStubs.CERT_SECURE_CODING
import static com.bbh.itss.beadle.frontend.support.ChangeStubs.CERT_TASKS
import static com.bbh.itss.beadle.frontend.support.ChangeStubs.STALE
import static com.bbh.itss.beadle.frontend.support.ChangeStubs.details
import static com.bbh.itss.beadle.frontend.support.StubResponse.problem
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat
import static com.microsoft.playwright.options.AriaRole.BUTTON

class ChangeTemplateAdminSpec extends BeadleSpecification {

    def "an admin keeps the change template of a product section by section, privileged accounts and default change tasks included"() {
        when:
        open('/admin/products/1')

        then:
        assertThat(page.locator('.breadcrumb a, .breadcrumb span:not(.sep)'))
                .hasText(['Beadle Admin', 'Product templates', 'CertScanner'] as String[])
        assertThat(page.locator('h1')).hasText('CertScanner')
        assertThat(page.locator('.banner.info')).hasCount(0)
        assertThat(defaults().locator('.template-card h3')).hasText(['Request details', 'Jira', 'Approval and notification',
                                                                     'Schedule', 'Planning', 'Privileged access',
                                                                     'Risk assessment', 'Secure coding'] as String[])
        assertThat(input(defaults(), 'Change number')).hasCount(0)
        hasValues(defaults(), ['Requested for'     : '', 'Business service': '', 'Assignment group': 'Technology Architecture',
                               'Affected CI'       : 'CertScanner', 'Business approver': 'Grace Turner',
                               'Level 1 manager'   : 'Olivia Bennett', 'Level 2 manager': 'James Carter',
                               'Installation start time': '18:00', 'Installation duration (hours)': '2',
                               'Post-Install validation duration (hours)': '1'])
        assertThat(select(defaults(), 'Jira project').locator('option')).hasText(['CERT - CertScanner', 'PAYHUB'] as String[])
        assertThat(selected(defaults(), 'Jira project')).hasText('CERT - CertScanner')
        assertThat(selected(defaults(), 'AI generated code')).hasText('')
        assertThat(hintOf(defaults(), 'Requested for')).hasText('If left empty: the user who opens the change')
        assertThat(hintOf(defaults(), 'Assigned to')).hasText('If left empty: the user who opens the change')
        assertThat(hintOf(defaults(), 'Business service')).hasText('If left empty: the business service of the product')
        assertThat(selected(defaults(), 'Downtime')).hasText('No')
        assertThat(selected(defaults(), 'How many privileged accounts')).hasText('None')
        assertThat(defaults().locator('.accounts')).hasCount(0)
        assertThat(selected(defaults(), 'Number of BBH users impacted')).hasText('5-25')
        assertThat(selected(defaults(), 'Platform status')).hasText('Existing')
        assertThat(page.locator('.default-tasks h3')).hasText('Default change tasks')
        assertThat(taskRows().locator('.kind')).hasText(['Release Management', 'Change task'] as String[])
        assertThat(taskRows().locator('.chip')).hasCount(0)
        assertThat(taskRows().nth(0).locator('beadle-label')).hasText(ADMIN_RELEASE_TASK_FIELDS as String[])
        assertThat(taskRows().nth(1).locator('beadle-label')).hasText(ADMIN_OTHER_TASK_FIELDS as String[])
        hasValues(taskRows().nth(0), ['Assignment group': 'Release Management', 'Affected CI': '', 'Application': 'CertScanner'])
        assertThat(input(taskRows().nth(0), 'Task start')).hasAttribute('placeholder', 'A minute after the installation start')
        assertThat(input(taskRows().nth(0), 'Task start')).isDisabled()
        assertThat(selected(taskRows().nth(0), 'Platform')).hasText('None')
        hasValues(taskRows().nth(1), ['Assignment group' : 'Technology Architecture',
                                      'Short description': 'Validate CertScanner in production',
                                      'Description'      : CERT_TASKS[1].description])
        assertThat(selected(taskRows().nth(1), 'Importance')).hasText('3 - Moderate')
        hasValues(defaults(), ['APO number'         : CERT_SECURE_CODING.apoNumber, 'Bitbucket URL': CERT_SECURE_CODING.bitbucketUrl,
                               'Artifact link'      : CERT_SECURE_CODING.artifactLink,
                               'QC application link': CERT_SECURE_CODING.qcApplicationLink])
        assertThat(input(defaults(), 'Secure coding ticket number')).hasCount(0)
        assertThat(input(defaults(), 'Implementation date')).hasCount(0)

        when:
        fillIn(defaults(), ['Assignment group'   : 'Certificate Services', 'Installation duration (hours)': '3',
                            'First use plan'     : 'The security office confirms the first scan.',
                            'APO number'         : 'APO-24680',
                            'QC application link': 'https://certscanner-qc.bbh.com'])
        choose(defaults(), 'AI generated code', 'Yes - 50% or more')
        choose(defaults(), 'Downtime', 'Yes')
        select(defaults(), 'Complexity of the change').click()

        then:
        assertThat(select(defaults(), 'Complexity of the change').locator('option')).hasText(['Simple', 'Moderate', 'Very'] as String[])

        when:
        choose(defaults(), 'Complexity of the change', 'Very')
        choose(defaults(), 'How many privileged accounts', '2')
        fillIn(defaults(), ['Person 1': 'Jane Smith', 'Privileged access 1': 'adm_jsmith',
                            'Person 2': 'Tom Brown', 'Privileged access 2': 'adm_tbrown', 'Action details': ACTION_DETAILS])
        button('Add change task', true).click()
        input(taskRows().nth(2), 'Assignment group').fill('release management')

        then:
        assertThat(defaults().locator('.accounts beadle-label'))
                .hasText(['Person 1', 'Privileged access 1', 'Person 2', 'Privileged access 2', 'Action details'] as String[])
        assertThat(taskRows().nth(2).locator('.kind')).hasText('Release Management')
        assertThat(taskRows().nth(2).locator('beadle-label')).hasText(ADMIN_RELEASE_TASK_FIELDS as String[])

        when:
        lookUp(taskRows().nth(2), 'Assignment group', 'data', 'Data Movement - API')
        choose(taskRows().nth(2), 'Importance', '2 - High')
        fillIn(taskRows().nth(2), ['Short description': 'Run the database scripts',
                                   'Description'      : 'Run the Liquibase changesets of CertScanner.'])
        choose(taskRows().nth(0), 'Platform', 'OpenShift')

        then:
        assertThat(taskRows().nth(2).locator('.kind')).hasText('Change task')
        assertThat(taskRows().nth(2).locator('beadle-label')).hasText(ADMIN_OTHER_TASK_FIELDS as String[])
        assertThat(input(taskRows().nth(0), 'Application')).hasValue('OCP')
        assertThat(input(taskRows().nth(0), 'Application')).isDisabled()

        when:
        button('Save template', true).click()

        then:
        assertThat(snackBar()).containsText('The change template of CertScanner has been saved.')
        with(awaitRequest('PUT', '/api/products/1/change-profile').json()) {
            version == 2
            template.assignmentGroup == 'Certificate Services'
            template.requestedFor == null
            template.aiGeneratedCode == 'Yes - 50% or more'
            template.downtime
            template.risk == null
            template.timing == [installationStart: '18:00', installationHours: 3, validationHours: 1]
            template.planning.firstUsePlan == 'The security office confirms the first scan.'
            template.riskAssessment.changeComplexity == 'Very'
            template.privilegedAccess == [required: true, users: [[user: 'Jane Smith', account: 'adm_jsmith'],
                                                                  [user: 'Tom Brown', account: 'adm_tbrown']],
                                          actionDetails: ACTION_DETAILS]
            template.secureCodingTicket == null
            template.secureCoding == CERT_SECURE_CODING + [apoNumber: 'APO-24680', qcApplicationLink: 'https://certscanner-qc.bbh.com']
            tasks == [CERT_TASKS[0] + [platform: 'OpenShift', application: 'OCP'], CERT_TASKS[1],
                      details('Data Movement - API', 'Run the database scripts', 'Run the Liquibase changesets of CertScanner.',
                              [importance: '2 - High'])]
        }

        when:
        choose(defaults(), 'How many privileged accounts', '1')
        button('Remove change task 1', true).click()
        button('Save template', true).click()

        then:
        with(awaitRequest('PUT', '/api/products/1/change-profile', 2).json()) {
            version == 3
            template.privilegedAccess.users == [[user: 'Jane Smith', account: 'adm_jsmith']]
            tasks*.shortDescription == ['Validate CertScanner in production', 'Run the database scripts']
        }

        when:
        open('/admin/products/1')

        then:
        hasValues(defaults(), ['Assignment group'   : 'Certificate Services', 'Person 1': 'Jane Smith',
                               'Privileged access 1': 'adm_jsmith', 'Action details': ACTION_DETAILS, 'APO number': 'APO-24680'])
        assertThat(selected(defaults(), 'AI generated code')).hasText('Yes - 50% or more')
        assertThat(selected(defaults(), 'How many privileged accounts')).hasText('1')
        assertThat(selected(defaults(), 'Complexity of the change')).hasText('Very')
        assertThat(selected(defaults(), 'Downtime')).hasText('Yes')
        assertThat(taskRows().locator('.kind')).hasText(['Change task', 'Change task'] as String[])
        hasValues(taskRows().nth(0), ['Short description': 'Validate CertScanner in production'])
        hasValues(taskRows().nth(1), ['Assignment group': 'Data Movement - API'])
        assertThat(selected(taskRows().nth(1), 'Importance')).hasText('2 - High')

        when:
        button('Remove change task 2', true).click()

        then:
        assertThat(taskRows()).hasCount(1)
        assertThat(button('Remove change task 1', true)).isDisabled()
        ownErrors().isEmpty()
    }

    def "a suggested change template is checked, a value Beadle refuses is marked on its field and a conflict is reloaded"() {
        when:
        open('/admin/products/2')

        then:
        assertThat(page.locator('h1')).hasText('Payments Hub')
        assertThat(page.locator('.banner.info')).containsText('Not saved yet')
        hasValues(defaults(), ['Assignment group': 'Payments Engineering', 'Affected CI': 'Payments Hub', 'Level 1 manager': ''])
        assertThat(selected(defaults(), 'Jira project')).hasText('PAYHUB')
        assertThat(selected(defaults(), 'Number of BBH users impacted')).hasText('Less than 5')
        assertThat(selected(defaults(), 'Business impact')).hasText('None')
        hasValues(taskRows().nth(0), ['Short description': 'Deploy Payments Hub to production'])

        when:
        input(defaults(), 'Backout plan').fill('')
        input(defaults(), 'Installation start time').fill('')
        choose(defaults(), 'How many privileged accounts', '1')
        input(taskRows().nth(1), 'Short description').fill(' ')
        button('Save template', true).click()

        then:
        hasErrors(defaults(), ['Backout plan': 'Required', 'Installation start time': 'Required', 'Person 1': 'Required',
                               'Privileged access 1': 'Required'])
        assertThat(errorOf(taskRows().nth(1), 'Short description')).hasText('Required')
        assertThat(saveError()).hasText('Some fields need your attention.')
        api.requests('PUT', '/api/products/2/change-profile').isEmpty()

        when:
        fillIn(defaults(), ['Backout plan': 'Switch the gateway back to the previous release.', 'Installation start time': '19:30'])
        lookUp(defaults(), 'Person 1', 'ann', 'Ann Lee')
        input(defaults(), 'Privileged access 1').fill('alee')
        input(taskRows().nth(1), 'Short description').fill('Validate the gateway')
        saveFromAnotherTab('/admin/products/2')
        button('Save template', true).click()

        then:
        assertThat(saveError()).hasText("The change template could not be saved: $STALE")
        awaitRequest('PUT', '/api/products/2/change-profile', 2).json().version == null

        when:
        button('Reload', true).click()

        then:
        assertThat(saveError()).hasCount(0)
        assertThat(page.locator('.banner.info')).hasCount(0)
        hasValues(defaults(), ['Installation start time': '18:00'])
        assertThat(selected(defaults(), 'How many privileged accounts')).hasText('None')

        when:
        fillIn(defaults(), ['Backout plan': 'Switch the gateway back to the previous release.', 'Installation start time': '19:30'])
        choose(defaults(), 'How many privileged accounts', '1')
        lookUp(defaults(), 'Person 1', 'ann', 'Ann Lee')
        input(defaults(), 'Privileged access 1').fill('alee')
        input(taskRows().nth(1), 'Short description').fill('Validate the gateway')
        api.respond('PUT', '/api/products/2/change-profile', problem(400, 'Bad Request', '2 fields are invalid',
                [problems: [[field: 'template.privilegedAccess.users[0].account', message: 'must be a privileged account'],
                          [field: 'tasks[1].assignedTo', message: 'is not a ProTech user']]]))
        button('Save template', true).click()

        then:
        assertThat(errorOf(defaults(), 'Privileged access 1')).hasText('must be a privileged account')
        assertThat(errorOf(taskRows().nth(1), 'Assigned to')).hasText('is not a ProTech user')
        assertThat(saveError()).hasText('The change template could not be saved: 2 fields are invalid')
        with(awaitRequest('PUT', '/api/products/2/change-profile', 3).json()) {
            version == 0
            template.timing.installationStart == '19:30'
            template.privilegedAccess == [required: true, users: [[user: 'Ann Lee', account: 'alee']], actionDetails: null]
            tasks*.shortDescription == ['Deploy Payments Hub to production', 'Validate the gateway']
        }
        ownErrors().findAll { !it.contains('400') && !it.contains('409') }.isEmpty()
    }

    Locator defaults() {
        page.locator('section.defaults beadle-change-template-form')
    }

    void saveFromAnotherTab(String path) {
        Page other = context.newPage()
        other.navigate(url(path))
        other.getByRole(BUTTON, new Page.GetByRoleOptions().setName('Save template').setExact(true)).click()
        assertThat(other.locator('beadle-toast')).containsText('has been saved')
        other.close()
    }
}
