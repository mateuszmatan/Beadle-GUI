import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Dialog, DialogRef } from '@angular/cdk/dialog';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { HTTP_URL_ERROR } from '../shared/form-controls';
import { aiGeneratedCodes, changeOptions, changeTemplate } from '../testing/change-fixtures';
import {
  buttonOf,
  choose,
  enter,
  errorOf,
  fieldOf,
  inputOf,
  optionsOf,
  selectOf,
  text,
} from '../testing/dom';
import { EXCLUDED_FROM_NEW_CHANGE, SectionKey, changeFacts } from './change-sections';
import { ChangeTemplateSection } from './change-template-section';
import { TemplateForm, templateForm, toTemplate } from './change-template-model';

const AI_GENERATED_CODE = '/api/lookups/ai-generated-code';

describe('ChangeTemplateSection', () => {
  let fixture: ComponentFixture<ChangeTemplateSection>;
  let http: HttpTestingController;
  let form: TemplateForm;

  const page = () => fixture.nativeElement as HTMLElement;
  const labels = () => [...page().querySelectorAll('beadle-form-field beadle-label')].map(text);
  const selected = (label: string) => text(selectOf(page(), label).selectedOptions[0]);

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ChangeTemplateSection],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function settle() {
    TestBed.tick();
    await new Promise((resolve) => setTimeout(resolve));
    TestBed.tick();
    fixture.detectChanges();
  }

  /** Shows the section; the request details also ask for the choices of AI generated code. */
  async function render(section: SectionKey, template = changeTemplate(), more = {}) {
    form = templateForm(template);
    fixture = TestBed.createComponent(ChangeTemplateSection);
    fixture.componentRef.setInput('form', form);
    fixture.componentRef.setInput('section', section);
    Object.entries(more).forEach(([name, value]) => fixture.componentRef.setInput(name, value));
    fixture.detectChanges();
    await settle();
    http.expectOne('/api/changes/options').flush(changeOptions());
    if (section === 'request') {
      http.expectOne(AI_GENERATED_CODE).flush(aiGeneratedCodes());
    }
    await settle();
    await settle();
  }

  async function chooseOption(label: string, option: string) {
    const select = selectOf(page(), label);
    const choices = optionsOf(select);
    choose(select, option);
    await settle();
    return choices;
  }

  it('shows the read-only facts first and then the request fields in the order of ProTech', async () => {
    await render(
      'request',
      changeTemplate({ requestedFor: 'Grace Turner', directBusinessService: 'Certificates' }),
      {
        facts: changeFacts({ number: null, state: 'DRAFT', openedBy: null }).slice(0, 2),
      },
    );

    expect(labels()).toEqual([
      'Change number',
      'Approval',
      'Requested for',
      'Requested by',
      'Business service',
      'Assignment group',
      'Category',
      'Assigned to',
      'Type',
      'Release',
      'Affected CI',
      'Incident',
      'Direct business service',
      'Problem',
      'AI generated code',
      'Risk',
      'Affected clients',
      'Users affected',
    ]);
    expect(inputOf(page(), 'Change number').value).toBe('');
    expect(inputOf(page(), 'Approval').readOnly).toBe(true);
    expect(inputOf(page(), 'Approval').value).toBe('Not Approved');
    expect(inputOf(page(), 'Requested for').value).toBe('Grace Turner');
    expect(inputOf(page(), 'Direct business service').readOnly).toBe(true);
    expect(selected('Category')).toBe('Application');
    expect(selected('Type')).toBe('Standard');
    expect(inputOf(page(), 'Risk').value).toBe('Moderate');
    expect(fieldOf(page(), 'Users affected')?.classList).toContain('span-12');
    expect(
      [...page().querySelectorAll('button.lookup')].map((button) =>
        button.getAttribute('aria-label'),
      ),
    ).toEqual([
      'Find Requested for',
      'Find Requested by',
      'Find Business service',
      'Find Assignment group',
      'Find Assigned to',
      'Find Release',
      'Find Affected CI',
      'Find Incident',
      'Find Problem',
      'Find Affected clients',
    ]);
    expect(
      ['Requested for', 'Release', 'Affected CI'].map((label) =>
        text(fieldOf(page(), label)?.querySelector('beadle-hint')),
      ),
    ).toEqual(['', '', '']);

    expect(await chooseOption('Type', 'Business Critical')).toEqual([
      'Standard',
      'Emergency',
      'Business Critical',
      'Model',
    ]);
    expect(form.controls.type.value).toBe('BUSINESS_CRITICAL');
    await chooseOption('Category', 'Database');
    expect(form.controls.category.value).toBe('Database');
  });

  it('leaves out the facts and fields the page hides, and still keeps and fills their values', async () => {
    const template = changeTemplate({ incident: 'INC0012345', risk: 'Moderate' });
    await render('request', template, {
      facts: changeFacts({ number: null, state: 'DRAFT', openedBy: 'Grace Turner' }),
      hidden: EXCLUDED_FROM_NEW_CHANGE,
    });

    expect(labels()).toEqual([
      'Opened by',
      'Requested for',
      'Requested by',
      'Business service',
      'Assignment group',
      'Category',
      'Assigned to',
      'Type',
      'Release',
      'Affected CI',
      'Problem',
      'AI generated code',
      'Affected clients',
      'Users affected',
    ]);
    expect(inputOf(page(), 'Opened by').value).toBe('Grace Turner');

    vi.spyOn(TestBed.inject(Dialog), 'open').mockReturnValue({
      closed: of({ value: 'Payments Hub', detail: 'Payments' }),
    } as unknown as DialogRef<unknown>);
    buttonOf(page(), 'Find Affected CI').click();
    await settle();
    expect(inputOf(page(), 'Affected CI').value).toBe('Payments Hub');
    expect(toTemplate(form)).toMatchObject({
      configurationItem: 'Payments Hub',
      directBusinessService: 'Payments',
      incident: 'INC0012345',
    });

    fixture.componentRef.setInput('hidden', ['incident']);
    await settle();
    expect(labels().slice(0, 4)).toEqual(['Change number', 'Approval', 'Opened by', 'State']);
    expect(labels()).not.toContain('Incident');
    expect(inputOf(page(), 'Direct business service').value).toBe('Payments');
    expect(fieldOf(page(), 'Risk')).not.toBeNull();
  });

  it('offers the choices ProTech lists for AI generated code, and none', async () => {
    form = templateForm(changeTemplate({ aiGeneratedCode: 'No' }));
    fixture = TestBed.createComponent(ChangeTemplateSection);
    fixture.componentRef.setInput('form', form);
    fixture.componentRef.setInput('section', 'request');
    fixture.detectChanges();
    await settle();
    http.expectOne('/api/changes/options').flush(changeOptions());
    const choices = http.expectOne(AI_GENERATED_CODE);
    expect(choices.request.params.keys()).toEqual([]);
    expect(selected('AI generated code')).toBe('No');
    choices.flush(aiGeneratedCodes());
    await settle();

    expect(selected('AI generated code')).toBe('No');
    expect(fieldOf(page(), 'AI generated code')?.querySelector('.required-marker')).toBeNull();
    expect(await chooseOption('AI generated code', 'Yes - 50% or more')).toEqual([
      '',
      'No',
      'Yes - less than 50%',
      'Yes - 50% or more',
    ]);
    expect(toTemplate(form).aiGeneratedCode).toBe('Yes - 50% or more');
    await chooseOption('AI generated code', '');
    expect(toTemplate(form).aiGeneratedCode).toBeNull();
  });

  it('still shows and keeps a stored AI generated code that ProTech no longer lists', async () => {
    await render('request', changeTemplate({ aiGeneratedCode: 'Yes - most of it' }));

    expect(selected('AI generated code')).toBe('Yes - most of it');
    expect(toTemplate(form).aiGeneratedCode).toBe('Yes - most of it');
    expect(await chooseOption('AI generated code', 'No')).toEqual([
      '',
      'No',
      'Yes - less than 50%',
      'Yes - 50% or more',
      'Yes - most of it',
    ]);
    await chooseOption('AI generated code', 'Yes - most of it');
    expect(form.controls.aiGeneratedCode.value).toBe('Yes - most of it');
  });

  it('says why the choices of AI generated code could not be loaded and loads them again', async () => {
    form = templateForm(changeTemplate({ aiGeneratedCode: 'No' }));
    fixture = TestBed.createComponent(ChangeTemplateSection);
    fixture.componentRef.setInput('form', form);
    fixture.componentRef.setInput('section', 'request');
    fixture.detectChanges();
    await settle();
    http.expectOne('/api/changes/options').flush(changeOptions());
    http
      .expectOne(AI_GENERATED_CODE)
      .flush({ detail: 'ProTech cannot be reached' }, { status: 502, statusText: 'Bad Gateway' });
    await settle();

    expect([...page().querySelectorAll('.choice-error')].map(text)).toEqual([
      'The choices of AI generated code could not be loaded: ProTech cannot be reached',
    ]);
    expect(optionsOf(selectOf(page(), 'AI generated code'))).toEqual(['', 'No']);
    expect(selected('AI generated code')).toBe('No');

    buttonOf(page(), 'Try again').click();
    await settle();
    http.expectOne(AI_GENERATED_CODE).flush(aiGeneratedCodes());
    await settle();
    expect(page().querySelector('.lists-error')).toBeNull();
    expect(optionsOf(selectOf(page(), 'AI generated code'))).toHaveLength(4);
    expect(form.controls.aiGeneratedCode.value).toBe('No');
  });

  it('tells the admin who fills the empty request fields', async () => {
    await render('request', changeTemplate(), { admin: true });

    expect(labels()).toEqual([
      'Requested for',
      'Requested by',
      'Business service',
      'Assignment group',
      'Category',
      'Assigned to',
      'Type',
      'Affected CI',
      'AI generated code',
      'Affected clients',
      'Users affected',
    ]);
    expect(text(fieldOf(page(), 'Requested for')?.querySelector('beadle-hint'))).toBe(
      'If left empty: the user who opens the change',
    );
    expect(text(fieldOf(page(), 'Assigned to')?.querySelector('beadle-hint'))).toBe(
      'If left empty: the user who opens the change',
    );
    expect(text(fieldOf(page(), 'Business service')?.querySelector('beadle-hint'))).toBe(
      'If left empty: the business service of the product',
    );
    expect(text(fieldOf(page(), 'Affected CI')?.querySelector('beadle-hint'))).toBe(
      'The system the change touches, as ProTech names it',
    );
    expect(page().querySelectorAll('.read-only input[readonly]')).toHaveLength(0);
  });

  it('offers the risk answers and computes the risk from them', async () => {
    await render('risk');

    expect(labels()).toEqual([
      'Number of BBH workgroups impacted',
      'Complexity of the change',
      'Number of BBH users impacted',
      'Complexity of validation',
      'Number of applications impacted',
      'Backout testing & duration',
      'Number of impacted clients outside BBH',
      'Platform status',
      'Business impact',
    ]);
    expect(await chooseOption('Number of BBH users impacted', 'All users')).toEqual([
      'Less than 5',
      '5-25',
      '26-250',
      'All users',
    ]);
    expect(form.controls.riskAssessment.controls.bbhUsers.value).toBe('All users');
    await chooseOption('Platform status', 'New');
    expect(form.controls.riskAssessment.controls.platformStatus.value).toBe('New');

    fixture.componentRef.setInput('section', 'request');
    await settle();
    http.expectOne(AI_GENERATED_CODE).flush(aiGeneratedCodes());
    expect(inputOf(page(), 'Risk').value).toBe('High');
    form.controls.riskAssessment.patchValue({
      bbhUsers: 'Less than 5',
      platformStatus: 'Existing',
      businessImpact: 'None',
    });
    await settle();
    expect(inputOf(page(), 'Risk').value).toBe('Low');
  });

  it('asks for the person and the account of as many privileged accounts as chosen, and for what they do', async () => {
    await render('privileged');

    expect(labels()).toEqual(['How many privileged accounts']);
    expect(await chooseOption('How many privileged accounts', '2')).toEqual([
      'None',
      '1',
      '2',
      '3',
      '4',
      '5',
      '6',
      '7',
    ]);
    expect(labels().slice(1)).toEqual([
      'Person 1',
      'Privileged access 1',
      'Person 2',
      'Privileged access 2',
      'Action details',
    ]);
    const accounts = page().querySelector('.accounts')!;
    expect(
      [...accounts.querySelectorAll('beadle-form-field')].map((field) =>
        field.classList.contains('span-6'),
      ),
    ).toEqual([true, true, true, true, false]);
    expect(accounts.querySelector('button.lookup')?.getAttribute('aria-label')).toBe(
      'Find Person 1',
    );
    const details = fieldOf(page(), 'Action details')!;
    expect(details.classList).toContain('span-12');
    expect(details.querySelector('textarea')).not.toBeNull();
    expect(details.querySelector('.required-marker')).toBeNull();
    enter(page(), 'Action details', ' Restart the scanner. ');
    enter(page(), 'Person 1', 'Jane Smith');
    enter(page(), 'Privileged access 1', 'adm_jsmith');
    await chooseOption('How many privileged accounts', '1');
    expect(toTemplate(form).privilegedAccess).toEqual({
      required: true,
      users: [{ user: 'Jane Smith', account: 'adm_jsmith' }],
      actionDetails: 'Restart the scanner.',
    });

    await chooseOption('How many privileged accounts', 'None');
    expect(page().querySelector('.accounts')).toBeNull();
    expect(fieldOf(page(), 'Action details')).toBeNull();
    expect(form.controls.privilegedAccess.controls.users.length).toBe(0);
    expect(toTemplate(form).privilegedAccess.actionDetails).toBeNull();

    await chooseOption('How many privileged accounts', '7');
    expect(inputOf(page(), 'Action details').value).toBe(' Restart the scanner. ');
    enter(page(), 'Action details', 'é'.repeat(1001));
    inputOf(page(), 'Action details').dispatchEvent(new Event('blur'));
    await settle();
    expect(errorOf(page(), 'Action details')).toContain('Too long: at most 2000 characters');
  });

  it('stacks the approvers, the Jira project and the secure coding ticket', async () => {
    await render('approvals');
    expect(labels()).toEqual([
      'Business approver',
      'Level 1 manager',
      'Level 2 manager',
    ]);
    expect(page().querySelector('.form-fields')?.classList).toContain('stacked');
    expect(inputOf(page(), 'Level 1 manager').value).toBe('Olivia Bennett');

    fixture.componentRef.setInput('section', 'jira');
    await settle();
    http.expectOne('/api/products/jira/projects').flush([
      { key: 'CERT', name: 'CertScanner' },
      { key: 'PAY', name: null },
    ]);
    await settle();
    expect(optionsOf(selectOf(page(), 'Jira project'))).toEqual(['CERT - CertScanner', 'PAY']);
    expect(text(selectOf(page(), 'Jira project').selectedOptions[0])).toBe('CERT - CertScanner');
    choose(selectOf(page(), 'Jira project'), 'PAY');
    expect(form.controls.jiraProjectKey.value).toBe('PAY');

    fixture.componentRef.setInput('section', 'secure');
    await settle();
    expect(labels()).toEqual([
      'Secure coding ticket number',
      'APO number',
      'Bitbucket URL',
      'Artifact link',
      'QC application link',
    ]);
    expect(inputOf(page(), 'Secure coding ticket number').readOnly).toBe(false);
    expect(inputOf(page(), 'APO number').value).toBe('APO-12345');
    expect(inputOf(page(), 'APO number').readOnly).toBe(true);
  });

  it('asks the template for the secure coding defaults of every change, without a ticket', async () => {
    await render('secure', changeTemplate(), { admin: true });

    expect(labels()).toEqual([
      'APO number',
      'Bitbucket URL',
      'Artifact link',
      'QC application link',
    ]);
    const bitbucket = inputOf(page(), 'Bitbucket URL');
    expect(bitbucket.readOnly).toBe(false);
    bitbucket.value = 'bitbucket.bbh.com';
    bitbucket.dispatchEvent(new Event('input'));
    bitbucket.dispatchEvent(new Event('blur'));
    await settle();
    expect(text(fieldOf(page(), 'Bitbucket URL')?.querySelector('beadle-error'))).toBe(
      HTTP_URL_ERROR,
    );
    expect(form.controls.secureCoding.controls.bitbucketUrl.value).toBe('bitbucket.bbh.com');
  });

  it('shows the planning texts and the schedule defaults of a template', async () => {
    await render('planning');
    expect(labels()).toEqual([
      'Test summary',
      'Implementation plan',
      'Validation plan',
      'Backout plan',
      'First use plan',
    ]);

    fixture.componentRef.setInput('section', 'schedule');
    await settle();
    expect(labels()).toEqual([
      'Installation start time',
      'Installation duration (hours)',
      'Post-Install validation duration (hours)',
      'Downtime',
    ]);
    expect(inputOf(page(), 'Installation start time').type).toBe('time');
    expect(selected('Downtime')).toBe('No');
    await chooseOption('Downtime', 'Yes');
    expect(form.controls.downtime.value).toBe(true);
  });

  it('shows the downtime field only when there is downtime', async () => {
    await render('schedule');
    expect(labels()).not.toContain('Downtime duration (hours)');

    await chooseOption('Downtime', 'Yes');
    expect(labels()).toContain('Downtime duration (hours)');

    form.controls.downtimeDuration.setValue(2);

    await chooseOption('Downtime', 'No');
    expect(labels()).not.toContain('Downtime duration (hours)');
    expect(form.controls.downtimeDuration.value).toBeNull();
  })

  it('says why the lists of the ProTech fields could not be loaded', async () => {
    form = templateForm(changeTemplate());
    fixture = TestBed.createComponent(ChangeTemplateSection);
    fixture.componentRef.setInput('form', form);
    fixture.componentRef.setInput('section', 'risk');
    fixture.detectChanges();
    await settle();
    http
      .expectOne('/api/changes/options')
      .flush({ detail: 'Database unavailable' }, { status: 500, statusText: 'Server Error' });
    await settle();

    expect(text(page().querySelector('.choice-error'))).toBe(
      'The lists of the ProTech fields could not be loaded: Database unavailable',
    );
    fixture.componentRef.setInput('section', 'planning');
    await settle();
    expect(page().querySelector('.choice-error')).toBeNull();

    fixture.componentRef.setInput('section', 'risk');
    await settle();
    buttonOf(page(), 'Try again').click();
    await settle();
    http.expectOne('/api/changes/options').flush(changeOptions());
    await settle();
    expect(page().querySelector('.lists-error')).toBeNull();
    expect(await chooseOption('Business impact', 'High')).toEqual([
      'None',
      'Low',
      'Medium',
      'High',
    ]);
  });
});
