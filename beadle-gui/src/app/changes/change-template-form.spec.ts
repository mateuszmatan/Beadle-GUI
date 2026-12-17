import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import {
  aiGeneratedCodes,
  changeOptions,
  changeSchedule,
  changeTemplate,
} from '../testing/change-fixtures';
import { fieldOf, inputOf, selectOf, text } from '../testing/dom';
import { JIRA_KEY_ERROR } from './change-template-model';
import { scheduleForm } from './change-schedule-model';
import { changeFacts } from './change-sections';
import { ChangeTemplateForm } from './change-template-form';
import { TemplateForm, templateForm } from './change-template-model';

describe('ChangeTemplateForm', () => {
  let fixture: ComponentFixture<ChangeTemplateForm>;
  let http: HttpTestingController;
  let form: TemplateForm;

  const page = () => fixture.nativeElement as HTMLElement;
  const titles = () => [...page().querySelectorAll('.template-card h3')].map(text);
  const leadOf = (title: string) =>
    text(page().querySelector(`.template-card[aria-label="${title}"] header p`));

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ChangeTemplateForm],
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

  async function render(
    inputs: (form: TemplateForm) => Record<string, unknown>,
    template = changeTemplate(),
  ) {
    form = templateForm(template);
    const resolved = inputs(form);
    fixture = TestBed.createComponent(ChangeTemplateForm);
    fixture.componentRef.setInput('form', form);
    Object.entries(resolved).forEach(([name, value]) =>
      fixture.componentRef.setInput(name, value),
    );
    fixture.detectChanges();
    await settle();
    http.expectOne('/api/changes/options').flush(changeOptions());
    http.expectOne('/api/lookups/ai-generated-code').flush(aiGeneratedCodes());
    if (resolved['admin'] === true) {
      http.expectOne('/api/products/jira/projects').flush([{ key: 'CERT', name: 'CertScanner' }]);
    }
    await settle();
    await settle();
  }

  it('shows the admin every section of the wizard with the Jira project and the schedule defaults', async () => {
    await render(() => ({ admin: true }));

    expect(titles()).toEqual([
      'Request details',
      'Jira',
      'Approval and notification',
      'Schedule',
      'Planning',
      'Privileged access',
      'Risk assessment',
      'Secure coding',
    ]);
    expect(text(selectOf(page(), 'Jira project').selectedOptions[0])).toBe('CERT - CertScanner');
    expect(form.controls.jiraProjectKey.value).toBe('CERT');
    expect(inputOf(page(), 'Installation start time').value).toBe('18:00');
    expect(fieldOf(page(), 'Change number')).toBeNull();
    expect(fieldOf(page(), 'Installation duration (hours)')).not.toBeNull();
    expect(fieldOf(page(), 'AI generated code')).not.toBeNull();
    expect(leadOf('Privileged access')).toBe('');
    expect(leadOf('Secure coding')).toContain('What a new secure coding ticket in CyberTrack');
  });

  it('shows the edit page the facts of the change and its schedule instead of the defaults', async () => {
    await render((template) => ({
      facts: changeFacts({ number: 'CHG0012345', state: 'DRAFT', openedBy: null }),
      hidden: ['incident'],
      schedule: scheduleForm(template.controls.downtime, changeSchedule()),
    }));

    expect(titles()).not.toContain('Jira');
    expect(titles()).toHaveLength(7);
    expect(inputOf(page(), 'Change number').value).toBe('CHG0012345');
    expect(fieldOf(page(), 'Incident')).toBeNull();
    expect(fieldOf(page(), 'Problem')).not.toBeNull();
    expect(leadOf('Privileged access')).toBe('');
    expect(fieldOf(page(), 'Jira project')).toBeNull();
    expect(inputOf(page(), 'Installation start').type).toBe('datetime-local');
    expect(fieldOf(page(), 'Post-install validation start')).not.toBeNull();
  });

  it('shows why a value is refused', async () => {
    await render(() => ({ admin: true }), changeTemplate({ jiraProjectKey: 'CERT-1' }));
    form.controls.timing.controls.installationStart.setValue('');
    form.markAllAsTouched();
    await settle();

    expect(text(fieldOf(page(), 'Jira project')?.querySelector('beadle-error'))).toBe(
      JIRA_KEY_ERROR,
    );
    expect(text(fieldOf(page(), 'Installation start time')?.querySelector('beadle-error'))).toBe(
      'Required',
    );
  });
});
