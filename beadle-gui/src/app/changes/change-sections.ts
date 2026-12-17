import {AbstractControl} from '@angular/forms';
import {area, choice, count, Field, FieldOption, find, line, mono} from '../shared/fields';
import {HTTP_URL_ERROR} from '../shared/form-controls';
import {APPROVAL_STATES, approvalOf, JiraProject, labelOf, ProductionChange, STATES} from './change-api';
import {JIRA_KEY_ERROR, MAX_PRIVILEGED_USERS, TemplateForm, TIME_ERROR,} from './change-template-model';

export type SectionKey =
  'request' | 'jira' | 'approvals' | 'schedule' | 'planning' | 'privileged' | 'risk' | 'secure';

export interface Section {
  key: SectionKey;
  step: string;
  title: string;
  lead?: string;
  adminLead?: string;
}

export interface Fact {
  key: string;
  label: string;
  value: string | null;
  mono?: boolean;
}

export const SECTIONS: readonly Section[] = [
  {
    key: 'request',
    step: 'Request data',
    title: 'Request details',
  },
  {
    key: 'jira',
    step: 'Jira',
    title: 'Jira',
  },
  {
    key: 'approvals',
    step: 'Approval',
    title: 'Approval and notification',
  },
  {
    key: 'schedule',
    step: 'Schedule',
    title: 'Schedule'
  },
  {
    key: 'planning',
    step: 'Planning',
    title: 'Planning',
  },
  {
    key: 'privileged',
    step: 'Privileged access',
    title: 'Privileged access',
  },
  {
    key: 'risk',
    step: 'Risk assessment',
    title: 'Risk assessment',
  },
  {
    key: 'secure',
    step: 'Secure coding',
    title: 'Secure coding',
    lead: 'The secure coding ticket of the release in CyberTrack, the Jira project SCP, and what it was created with.',
    adminLead:
      'What a new secure coding ticket in CyberTrack starts with. The ticket itself is created for each change, after the change exists in ProTech.',
  },
];

export const WIZARD_SECTIONS = SECTIONS.filter((section) => section.key !== 'secure');

export function changeFacts(
  change: Pick<ProductionChange, 'number' | 'state' | 'openedBy'>,
): Fact[] {
  return [
    {key: 'number', label: 'Change number', value: change.number, mono: true},
    {key: 'approval', label: 'Approval', value: labelOf(APPROVAL_STATES, approvalOf(change.state))},
    {key: 'openedBy', label: 'Opened by', value: change.openedBy},
    {key: 'state', label: 'State', value: labelOf(STATES, change.state)},
  ];
}

export const OPENER_HINT = 'If left empty: the user who opens the change';

const BUSINESS_SERVICE_HINT = 'If left empty: the business service of the product';

const person = (key: string, label: string, span = 6) => line(key, label, '', span, find('users'));

export const REQUEST_FIELDS: readonly Field[] = [
  person('requestedFor', 'Requested for'),
  person('requestedBy', 'Requested by'),
  line('businessService', 'Business service', '', 6, find('business-services')),
  line('assignmentGroup', 'Assignment group', '', 6, find('assignment-groups')),
  choice('category', 'Category', []),
  person('assignedTo', 'Assigned to'),
  choice('type', 'Type', []),
  line('release', 'Release', '', 6, find('releases')),
  line('configurationItem', 'Affected CI', '', 6, find('configuration-items', {detail: 'directBusinessService'})),
  mono('incident', 'Incident', '', 6, {...find('incidents'), placeholder: 'INC0012345'}),
  line('directBusinessService', 'Direct business service', '', 6, {
    readonly: true,
    hint: 'Filled in from the Affected CI',
  }),
  mono('problem', 'Problem', '', 6, {...find('problems'), placeholder: 'PRB0001234'}),
  choice('aiGeneratedCode', 'AI generated code', []),
];

export const RISK = {key: 'risk', label: 'Risk', hint: 'Worked out from the risk assessment'};

export const EXCLUDED_FROM_ADMIN_TEMPLATE = ['incident', 'problem', 'release', 'directBusinessService', RISK.key];

/**
 * The facts and fields New Change neither asks for nor reviews: the change keeps them, most of
 * them for ProTech to fill.
 */
export const EXCLUDED_FROM_NEW_CHANGE = ['number', 'approval', 'state', 'incident', 'directBusinessService', RISK.key];

export const CLOSING_FIELDS: readonly Field[] = [
  line('affectedClients', 'Affected clients', '', 6, find('clients', {append: true})),
  area('usersAffected', 'Users affected', '', 12),
];

export const ADMIN_HINTS: Record<string, string> = {
  requestedFor: OPENER_HINT,
  requestedBy: OPENER_HINT,
  assignedTo: OPENER_HINT,
  businessService: BUSINESS_SERVICE_HINT,
  configurationItem: 'The system the change touches, as ProTech names it',
};


export const APPROVAL_FIELDS: readonly Field[] = [
  person('businessApprover', 'Business approver'),
  person('l1Manager', 'Level 1 manager'),
  person('l2Manager', 'Level 2 manager'),
];

const YES_NO: FieldOption[] = [
  {value: false, label: 'No'},
  {value: true, label: 'Yes'},
];

export const DOWNTIME_FIELDS: readonly Field[] = [choice('downtime', 'Downtime', YES_NO)];

export const DOWNTIME_DETAILS_FIELDS: readonly Field[] = [count('downtimeDuration', 'Downtime duration (hours)', '', 6)];

export const TIMING_FIELDS: readonly Field[] = [
  line('installationStart', 'Installation start time', '', 6, { type: 'time', error: TIME_ERROR, labelHint: 'Combined with the Jira release date to generate full Installation Start Date' }),
  count('installationHours', 'Installation duration (hours)', '', 6, { min: 1, max: 72, labelHint: 'Added to the Installation Start Date to calculate the Installation End Date. Installation window is the time allocated for deploying changes to Production and should not include the post-installation validation window.' }),
  count('validationHours', 'Post-Install validation duration (hours)', '', 6, { min: 0, max: 72, labelHint: 'Added to the Post-Install Validation Start Date to calculate the Post-Install Validation End Date. Post-installation validation window starts when the installation window ends and covers the time it would take to complete the documented post-installation validation plan. The post-installation validation window should not include Sunday Health Checks, or the time allocated for monitoring the application through first use.' }),
];

export const PLANNING_FIELDS: readonly Field[] = [
  area('testSummary', 'Test summary', '', 12),
  area('implementationPlan', 'Implementation plan', '', 12),
  area('validationPlan', 'Validation plan', '', 12),
  area('backoutPlan', 'Backout plan', '', 12),
  area('firstUsePlan', 'First use plan', '', 12),
];

const COUNTS: FieldOption[] = Array.from({length: MAX_PRIVILEGED_USERS + 1}, (_, n) => ({
  value: n,
  label: n ? String(n) : 'None',
}));

export const COUNT_FIELDS: readonly Field[] = [
  choice('count', 'How many privileged accounts', COUNTS),
];

export const USER_FIELDS: readonly Field[] = [
  person('user', 'Person'),
  mono('account', 'Privileged access'),
];

export const ACTION_FIELDS: readonly Field[] = [area('actionDetails', 'Action details', '', 12)];

export const RISK_FIELDS: readonly Field[] = [
  choice('bbhWorkgroups', 'Number of BBH workgroups impacted', []),
  choice('changeComplexity', 'Complexity of the change', []),
  choice('bbhUsers', 'Number of BBH users impacted', []),
  choice('validationComplexity', 'Complexity of validation', []),
  choice('bbhApplications', 'Number of applications impacted', []),
  choice('backoutTesting', 'Backout testing & duration', []),
  choice('clientsOutsideBbh', 'Number of impacted clients outside BBH', []),
  choice('platformStatus', 'Platform status', []),
  choice('businessImpact', 'Business impact', []),
];

export const SECURE_FIELDS: readonly Field[] = [
  mono('secureCodingTicket', 'Secure coding ticket number', '', 6, {
    hint: 'The CyberTrack ticket, such as SCP-1234',
  }),
];

export const SECURE_CODING_FIELDS: readonly Field[] = [
  mono('apoNumber', 'APO number', '', 6, {hint: 'The ID of the application in Apollo'}),
  mono('implementationDate', 'Implementation date', '', 6, {
    readonly: true,
    hint: 'The day the installation starts, as MMDDYYYY',
  }),
  line('bitbucketUrl', 'Bitbucket URL', '', 6, {
    hint: 'The repository, for the SAST scan',
    error: HTTP_URL_ERROR,
  }),
  line('artifactLink', 'Artifact link', '', 6, {
    hint: 'The build in Jenkins or the artifact in Nexus, for the OSA (Nexus IQ) scan',
    error: HTTP_URL_ERROR,
  }),
  line('qcApplicationLink', 'QC application link', '', 6, {
    hint: 'The application on QC, for the DAST scan',
    error: HTTP_URL_ERROR,
  }),
];

export const SECURE_DEFAULT_FIELDS = SECURE_CODING_FIELDS.filter(
  (field) => field.key !== 'implementationDate',
);

const GROUPS = [
  {key: 'approvers', label: 'Approvers'},
  {key: 'timing', label: 'Schedule defaults'},
  {key: 'planning', label: 'Planning'},
  {key: 'privilegedAccess', label: 'Privileged access'},
  {key: 'riskAssessment', label: 'Risk assessment'},
  {key: 'secureCoding', label: 'Secure coding'},
];

const LABELS: [string, readonly Pick<Field, 'key' | 'label'>[]][] = [
  [
    '',
    [
      ...[],
      ...REQUEST_FIELDS,
      RISK,
      ...CLOSING_FIELDS,
      ...DOWNTIME_FIELDS,
      ...SECURE_FIELDS,
      {key: 'jiraProjectKey', label: 'Jira project'},
      ...GROUPS,
    ],
  ],
  ['approvers.', APPROVAL_FIELDS],
  ['timing.', TIMING_FIELDS],
  ['planning.', PLANNING_FIELDS],
  ['privilegedAccess.', [...COUNT_FIELDS, ...ACTION_FIELDS, {key: 'users', label: 'Privileged accounts'}]],
  ['privilegedAccess.users.', USER_FIELDS],
  ['riskAssessment.', RISK_FIELDS],
  ['secureCoding.', SECURE_DEFAULT_FIELDS],
];

export function templateLabel(path: string): string | null {
  const plain = path.replace(/\[\d+]/g, '');
  for (const [prefix, fields] of LABELS) {
    const found = fields.find((field) => prefix + field.key === plain);
    if (found) {
      return found.label;
    }
  }
  return null;
}

const CONTROLS: Record<SectionKey, readonly string[]> = {
  request: [...REQUEST_FIELDS, ...CLOSING_FIELDS].map((field) => field.key),
  jira: ['jiraProjectKey'],
  approvals: ['approvers'],
  schedule: ['downtime', 'timing'],
  planning: ['planning'],
  privileged: ['privilegedAccess'],
  risk: ['riskAssessment'],
  secure: ['secureCodingTicket', 'secureCoding'],
};

export function sectionControls(form: TemplateForm, section: SectionKey): AbstractControl[] {
  return CONTROLS[section].map((key) => form.get(key)!);
}

export function jiraProjectsFields(projects: JiraProject[]) {
  const options = projects.map(({key, name}) => ({value: key, label: name ? `${key} - ${name}` : key}));
  return [choice('jiraProjectKey', 'Jira project', options, '', 6, {error: JIRA_KEY_ERROR})];
}
