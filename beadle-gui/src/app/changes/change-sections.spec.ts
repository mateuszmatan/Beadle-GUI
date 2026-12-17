import { changeTemplate } from '../testing/change-fixtures';
import {
  EXCLUDED_FROM_NEW_CHANGE,
  REQUEST_FIELDS,
  SECTIONS,
  changeFacts,
  jiraProjectsFields,
  sectionControls,
  templateLabel,
} from './change-sections';
import { templateForm } from './change-template-model';

describe('change sections', () => {
  it('names the fields by their path', () => {
    expect(templateLabel('configurationItem')).toBe('Affected CI');
    expect(templateLabel('requestedFor')).toBe('Requested for');
    expect(templateLabel('risk')).toBe('Risk');
    expect(templateLabel('aiGeneratedCode')).toBe('AI generated code');
    expect(templateLabel('privilegedAccess.actionDetails')).toBe('Action details');
    expect(templateLabel('description')).toBeNull();
    expect(templateLabel('secureCodingTicket')).toBe('Secure coding ticket number');
    expect(templateLabel('approvers.l2Manager')).toBe('Level 2 manager');
    expect(templateLabel('timing.installationStart')).toBe('Installation start time');
    expect(templateLabel('privilegedAccess.users')).toBe('Privileged accounts');
    expect(templateLabel('privilegedAccess.users[2].user')).toBe('Person');
    expect(templateLabel('privilegedAccess.users[2].account')).toBe('Privileged access');
    expect(templateLabel('secureCoding.apoNumber')).toBe('APO number');
    expect(templateLabel('secureCoding.qcApplicationLink')).toBe('QC application link');
    expect(templateLabel('secureCoding')).toBe('Secure coding');
    expect(templateLabel('riskAssessment.clientsOutsideBbh')).toBe(
      'Number of impacted clients outside BBH',
    );
    expect(templateLabel('approvers')).toBe('Approvers');
    expect(templateLabel('timing')).toBe('Schedule defaults');
    expect(templateLabel('privilegedAccess')).toBe('Privileged access');
    expect(templateLabel('riskAssessment')).toBe('Risk assessment');
    expect(templateLabel('unknown')).toBeNull();
  });

  it('states the number, approval, opener and state of a change, created or not', () => {
    expect(
      changeFacts({ number: 'CHG0012345', state: 'PRIMARY_APPROVAL', openedBy: 'Grace Turner' }),
    ).toEqual([
      {
        key: 'number',
        label: 'Change number',
        value: 'CHG0012345',
        mono: true,
      },
      { key: 'approval', label: 'Approval', value: 'Requested' },
      { key: 'openedBy', label: 'Opened by', value: 'Grace Turner' },
      { key: 'state', label: 'State', value: 'Primary Approval' },
    ]);
    const draft = changeFacts({ number: null, state: 'DRAFT', openedBy: null });
    expect(draft.map((fact) => fact.value)).toEqual([null, 'Not Approved', null, 'Draft']);
    expect(
      draft.filter((fact) => !EXCLUDED_FROM_NEW_CHANGE.includes(fact.key)).map((fact) => fact.label),
    ).toEqual(['Opened by']);
  });

  it('asks for AI generated code after the problem and explains neither the release nor the affected CI', () => {
    const fields = Object.fromEntries(REQUEST_FIELDS.map((field) => [field.key, field]));

    expect(REQUEST_FIELDS.map((field) => field.key).slice(-2)).toEqual([
      'problem',
      'aiGeneratedCode',
    ]);
    expect(fields['aiGeneratedCode'].kind).toBe('select');
    expect([fields['release'].hint, fields['configurationItem'].hint]).toEqual([
      undefined,
      undefined,
    ]);
    expect(fields['configurationItem'].lookup).toEqual({
      kind: 'configuration-items',
      detail: 'directBusinessService',
    });
    expect(SECTIONS.find((section) => section.key === 'privileged')?.lead).toBeUndefined();
  });

  it('names a Jira project by its key and its name, and chooses it by its key', () => {
    const [field] = jiraProjectsFields([
      { key: 'CERT', name: 'CertScanner' },
      { key: 'PAY', name: null },
    ]);

    expect(field.options).toEqual([
      { value: 'CERT', label: 'CERT - CertScanner' },
      { value: 'PAY', label: 'PAY' },
    ]);
  });

  it('gives the controls each section shows', () => {
    const form = templateForm(changeTemplate());

    expect(sectionControls(form, 'request')).toContain(form.controls.usersAffected);
    expect(sectionControls(form, 'request')).toContain(form.controls.aiGeneratedCode);
    expect(sectionControls(form, 'request')).toContain(form.controls.incident);
    expect(sectionControls(form, 'request')).not.toContain(form.controls.jiraProjectKey);
    expect(sectionControls(form, 'approvals')).toEqual([form.controls.approvers]);
    expect(sectionControls(form, 'schedule')).toEqual([
      form.controls.downtime,
      form.controls.timing,
    ]);
    expect(sectionControls(form, 'secure')).toEqual([
      form.controls.secureCodingTicket,
      form.controls.secureCoding,
    ]);
  });
});
