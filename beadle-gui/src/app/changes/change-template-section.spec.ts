import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HTTP_URL_ERROR } from '../shared/form-controls';
import { changeOptions, changeTemplate } from '../testing/change-fixtures';
import { buttonOf, choose, fieldOf, inputOf, optionsOf, selectOf, text } from '../testing/dom';
import { SectionKey } from './change-sections';
import { ChangeTemplateSection } from './change-template-section';
import { TemplateForm, templateForm } from './change-template-model';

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

  async function render(section: SectionKey, template = changeTemplate(), more = {}) {
    form = templateForm(template);
    fixture = TestBed.createComponent(ChangeTemplateSection);
    fixture.componentRef.setInput('form', form);
    fixture.componentRef.setInput('section', section);
    Object.entries(more).forEach(([name, value]) => fixture.componentRef.setInput(name, value));
    fixture.detectChanges();
    await settle();
    http.expectOne('/api/changes/options').flush(changeOptions());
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
        facts: [
          { label: 'Change number', value: null, placeholder: 'Given by ProTech when created' },
          { label: 'Approval', value: 'Not Approved' },
        ],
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
      'Risk',
      'Affected clients',
      'Users affected',
    ]);
    expect(inputOf(page(), 'Change number').placeholder).toBe('Given by ProTech when created');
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
    expect(text(fieldOf(page(), 'Requested for')?.querySelector('beadle-hint'))).toBe('');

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

  it('tells the admin who fills the empty request fields', async () => {
    await render('request', changeTemplate(), { admin: true });

    expect(text(fieldOf(page(), 'Requested for')?.querySelector('beadle-hint'))).toBe(
      'If left empty: the user who opens the change',
    );
    expect(text(fieldOf(page(), 'Assigned to')?.querySelector('beadle-hint'))).toBe(
      'If left empty: the user who opens the change',
    );
    expect(text(fieldOf(page(), 'Business service')?.querySelector('beadle-hint'))).toBe(
      'If left empty: the business service of the product',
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
    expect(inputOf(page(), 'Risk').value).toBe('High');
    form.controls.riskAssessment.patchValue({
      bbhUsers: 'Less than 5',
      platformStatus: 'Existing',
      businessImpact: 'None',
    });
    await settle();
    expect(inputOf(page(), 'Risk').value).toBe('Low');
  });

  it('asks for the person and the account of as many privileged accounts as chosen', async () => {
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
    ]);
    const accounts = page().querySelector('.accounts')!;
    expect(
      [...accounts.querySelectorAll('beadle-form-field')].every((field) =>
        field.classList.contains('span-6'),
      ),
    ).toBe(true);
    expect(accounts.querySelector('button.lookup')?.getAttribute('aria-label')).toBe(
      'Find Person 1',
    );

    await chooseOption('How many privileged accounts', 'None');
    expect(page().querySelector('.accounts')).toBeNull();
    expect(form.controls.privilegedAccess.controls.users.length).toBe(0);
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
    http.expectOne('/api/products/jira/projects').flush([{ key: 'CERT' }]);
    await settle();
    expect(text(selectOf(page(), 'Jira project').selectedOptions[0])).toBe('CERT');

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
