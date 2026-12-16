import { TestBed } from '@angular/core/testing';
import { changeTask, changeTemplate, productionChange } from '../testing/change-fixtures';
import { text } from '../testing/dom';
import { STATES, WorkflowStep } from './change-api';
import { windowText } from './change-model';
import { STATE_MEANINGS, WorkflowProgress, stateNow, stages } from './workflow-progress';

const escalated: WorkflowStep[] = [
  { state: 'DRAFT', enteredAt: '2026-10-07T09:00:00Z' },
  { state: 'BUSINESS_APPROVAL', enteredAt: '2026-10-07T09:02:00Z' },
  { state: 'PRIMARY_APPROVAL', enteredAt: '2026-10-07T09:04:00Z' },
  { state: 'SECONDARY_APPROVAL', enteredAt: '2026-10-07T09:06:00Z' },
  { state: 'SUPPORT_APPROVAL', enteredAt: '2026-10-07T09:08:00Z' },
  { state: 'CTASK_APPROVAL', enteredAt: '2026-10-07T09:10:00Z' },
  { state: 'IMPLEMENTATION', enteredAt: '2026-10-07T09:14:00Z' },
];

describe('workflow progress', () => {
  it('marks the stages reached, the current one, the skipped ones and the later ones', () => {
    expect(stages('IMPLEMENTATION', escalated).map((stage) => stage.status)).toEqual([
      'done',
      'done',
      'done',
      'done',
      'done',
      'done',
      'skipped',
      'current',
      'later',
    ]);
    expect(stages('IMPLEMENTATION', escalated)[7].enteredAt).toBe('2026-10-07T09:14:00Z');
    expect(stages('IMPLEMENTATION', escalated)[6].enteredAt).toBeNull();
    expect(stages('DRAFT', escalated.slice(0, 1)).map((stage) => stage.label)).toEqual([
      'Draft',
      'Business Approval',
      'Primary Approval',
      'Secondary Approval',
      'Support Approval',
      'CTask Approval',
      'Escalated Approval',
      'In Progress',
      'Closed',
    ]);
  });

  it('takes the last time a stage was entered and hides the time of a later stage', () => {
    const again: WorkflowStep[] = [
      { state: 'DRAFT', enteredAt: '2026-10-07T09:00:00Z' },
      { state: 'BUSINESS_APPROVAL', enteredAt: '2026-10-07T09:02:00Z' },
      { state: 'DRAFT', enteredAt: '2026-10-07T09:05:00Z' },
    ];

    const [draft, business] = stages('DRAFT', again);
    expect(draft).toMatchObject({ status: 'current', enteredAt: '2026-10-07T09:05:00Z' });
    expect(business).toMatchObject({ status: 'later', enteredAt: null });
  });

  it('shows the nine stages with the time each was entered', () => {
    const fixture = TestBed.createComponent(WorkflowProgress);
    fixture.componentRef.setInput('state', 'IMPLEMENTATION');
    fixture.componentRef.setInput('workflow', escalated);
    fixture.detectChanges();
    const items = [...(fixture.nativeElement as HTMLElement).querySelectorAll('li')];

    expect(items).toHaveLength(9);
    expect(items.map((item) => item.className)).toEqual([
      'done',
      'done',
      'done',
      'done',
      'done',
      'done',
      'skipped',
      'current',
      'later',
    ]);
    expect(text(items[0])).toMatch(/^1Draft 7 Oct, \d\d:\d\d$/);
    expect(text(items[4])).toMatch(/^5Support Approval 7 Oct, \d\d:\d\d$/);
    expect(text(items[6])).toBe('7Escalated Approval Skipped');
    expect(items[7].getAttribute('aria-current')).toBe('step');
    expect(text(items[7])).toMatch(/^8In Progress 7 Oct, \d\d:\d\d$/);
    expect(text(items[8])).toBe('9Closed');
  });

  it('says in plain words what each state means and what the change waits for', () => {
    expect(STATES.map((state) => STATE_MEANINGS[state.value])).toEqual([
      'Not sent for approval yet',
      'Waiting for the business approver',
      'Waiting for the Level 1 manager',
      'Waiting for the Level 2 manager',
      'Waiting for the support approver',
      'Waiting for every change task to be approved',
      'Short notice: waiting for an escalated approval',
      'All change tasks approved; installs in its window',
      'Completed',
    ]);
    const change = productionChange();
    const now = (state: (typeof STATES)[number]['value'], template = change.template) =>
      stateNow({ ...change, state, template });
    const { installationStart, installationEnd } = change.schedule;

    expect(now('DRAFT')).toBe(
      'The change is drafted but not yet sent for approval. The business approver is asked first.',
    );
    expect(now('BUSINESS_APPROVAL')).toBe(
      'Waiting for the business approver to approve the change in ProTech.',
    );
    expect(now('SECONDARY_APPROVAL')).toBe(
      'Waiting for the Level 2 manager, James Carter, to approve the change in ProTech.',
    );
    expect(
      now(
        'PRIMARY_APPROVAL',
        changeTemplate({
          approvers: {
            businessApprover: null,
            l1Manager: null,
            l2Manager: null,
          },
        }),
      ),
    ).toBe('Waiting for the Level 1 manager to approve the change in ProTech.');
    expect(now('SUPPORT_APPROVAL')).toBe(
      'Waiting for the support approver to approve the change in ProTech.',
    );
    const setByProTech = changeTemplate();
    setByProTech.approvers.supportApprover = 'Kenji Watanabe';
    expect(now('SUPPORT_APPROVAL', setByProTech)).toBe(
      'Waiting for the support approver, Kenji Watanabe, to approve the change in ProTech.',
    );
    expect(now('CTASK_APPROVAL')).toBe(
      'Waiting for the approvers of each change task in ProTech: 0 of 1 approved. The change goes In Progress once every change task is approved.',
    );
    expect(
      stateNow({
        ...change,
        state: 'CTASK_APPROVAL',
        tasks: [
          changeTask({ approval: 'APPROVED' }),
          changeTask({ approval: 'REQUESTED' }),
          changeTask({ state: 'CANCELED' }),
        ],
      }),
    ).toBe(
      'Waiting for the approvers of each change task in ProTech: 1 of 2 approved. The change goes In Progress once every change task is approved.',
    );
    expect(stateNow({ ...change, state: 'CTASK_APPROVAL', tasks: [] })).toBe(
      'Waiting for the approvers of each change task in ProTech: none added yet, and the change needs at least one. The change goes In Progress once every change task is approved.',
    );
    expect(now('ESCALATED_APPROVAL')).toBe(
      'The installation is at short notice, so the change waits for an escalated approval in ProTech.',
    );
    expect(now('IMPLEMENTATION')).toBe(
      `Every change task is approved. The teams carry out the change tasks in the installation window, ${windowText(installationStart, installationEnd)}.`,
    );
    expect(now('CLOSED')).toBe('The change is complete and can no longer be changed in ProTech.');
  });
});
