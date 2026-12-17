import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { ChangePlanning, ChangeType, ProductionChange, RiskQuestion } from './change-api';
import { momentText, windowText } from './change-model';
import { ChangeOptionLists } from './change-options';
import {
  EXCLUDED_FROM_NEW_CHANGE,
  Fact,
  RISK_FIELDS,
  SECTIONS,
  SectionKey,
  changeFacts,
  templateLabel,
} from './change-sections';
import { TIME_ZONE_NOTE } from '../shared/formatting';

interface Row {
  /** What a layout leaves the row out by. */
  key?: string;
  term: string;
  value: string | null;
  mono?: boolean;
}

interface Block {
  title: string;
  rows: Row[];
  note?: string;
}

type Rows = Omit<Block, 'title'>;

const PLANS: (keyof ChangePlanning)[] = [
  'testSummary',
  'implementationPlan',
  'validationPlan',
  'backoutPlan',
  'firstUsePlan',
];

const RISKS = RISK_FIELDS.map((field) => field.key as RiskQuestion);

const factRow = ({ key, label, value, mono }: Fact): Row => ({
  key,
  term: label,
  value,
  mono: mono && value !== null,
});

const row = (path: string, value: string | null, mono = false): Row => ({
  key: path,
  term: templateLabel(path) ?? path,
  value,
  mono,
});

function downtimeText(change: ProductionChange): string {
  const { downtimeStart, downtimeEnd } = change.schedule;
  if (!change.template.downtime) {
    return 'No';
  }
  return downtimeStart && downtimeEnd ? windowText(downtimeStart, downtimeEnd) : 'Yes';
}

export type SummaryLayout = 'review' | 'key' | 'details';

type BlockKey = Exclude<SectionKey, 'planning'>;

interface Layout {
  columns: BlockKey[][];
  /** The keys of the rows the layout leaves out. */
  without?: readonly string[];
  /** Whether the layout leaves the notes under its blocks out as well. */
  plain?: boolean;
}

const LAYOUTS: Record<SummaryLayout, Layout> = {
  review: {
    columns: [['request'], ['jira', 'schedule', 'approvals'], ['risk', 'privileged']],
    without: [...EXCLUDED_FROM_NEW_CHANGE, 'product', 'productBusinessService'],
    plain: true,
  },
  key: { columns: [['schedule'], ['jira']] },
  details: { columns: [['request'], ['risk', 'privileged', 'secure']] },
};

const KEY_TITLES: Partial<Record<BlockKey, string>> = {
  schedule: 'When it installs',
  jira: 'What it delivers',
};

const keys = (list: readonly string[]) => (list.length ? list.join(' ') : 'None');

export function summaryColumns(
  change: ProductionChange,
  typeLabel: (type: ChangeType) => string,
  layout: SummaryLayout,
): Block[][] {
  const t = change.template;
  const s = change.schedule;
  const access = t.privilegedAccess;
  const blocks: Record<BlockKey, Rows> = {
    request: {
      rows: [
        ...changeFacts(change).map(factRow),
        row('requestedFor', t.requestedFor),
        row('requestedBy', t.requestedBy),
        row('businessService', t.businessService),
        row('assignmentGroup', t.assignmentGroup),
        row('category', t.category),
        row('assignedTo', t.assignedTo),
        { term: 'Type', value: typeLabel(t.type) },
        row('release', t.release),
        row('configurationItem', t.configurationItem),
        row('incident', t.incident, true),
        row('directBusinessService', t.directBusinessService),
        row('problem', t.problem, true),
        row('aiGeneratedCode', t.aiGeneratedCode),
        row('risk', t.risk),
        row('affectedClients', t.affectedClients),
        row('usersAffected', t.usersAffected),
      ],
    },
    jira: {
      rows: [
        { key: 'product', term: 'Product', value: change.productName },
        {
          key: 'productBusinessService',
          term: 'Business service of the product',
          value: change.businessServiceName,
        },
        { term: 'Fix Version', value: change.fixVersion, mono: true },
        row('jiraProjectKey', t.jiraProjectKey, true),
        { term: 'Epics', value: keys(change.epicKeys), mono: true },
        { term: 'Stories', value: keys(change.storyKeys), mono: true },
      ],
      note: 'Fix Version is the Jira release the change delivers.',
    },
    schedule: {
      rows: [
        { term: 'Installation', value: windowText(s.installationStart, s.installationEnd) },
        { term: 'Validation', value: windowText(s.validationStart, s.validationEnd) },
        { term: 'First use', value: momentText(s.firstUsage) },
        { term: 'Downtime', value: downtimeText(change) },
      ],
      note: TIME_ZONE_NOTE,
    },
    approvals: {
      rows: [
        row('approvers.businessApprover', t.approvers.businessApprover),
        row('approvers.l1Manager', t.approvers.l1Manager),
        row('approvers.l2Manager', t.approvers.l2Manager),
      ],
      note: 'They approve the change in ProTech in this order.',
    },
    risk: {
      rows: RISKS.map((key) => row(`riskAssessment.${key}`, t.riskAssessment[key])),
    },
    privileged: {
      rows: access.required
        ? [
            ...access.users.map((user) => ({ term: user.user, value: user.account, mono: true })),
            row('privilegedAccess.actionDetails', access.actionDetails),
          ]
        : [{ term: 'Needed', value: 'No' }],
    },
    secure: {
      rows: [
        row('secureCodingTicket', t.secureCodingTicket, true),
        row('secureCoding.apoNumber', t.secureCoding.apoNumber, true),
        row('secureCoding.bitbucketUrl', t.secureCoding.bitbucketUrl),
        row('secureCoding.artifactLink', t.secureCoding.artifactLink),
        row('secureCoding.qcApplicationLink', t.secureCoding.qcApplicationLink),
      ],
      note: 'The ticket lives in CyberTrack, the Jira project SCP.',
    },
  };
  const title = (key: BlockKey) =>
    (layout === 'key' && KEY_TITLES[key]) || SECTIONS.find((section) => section.key === key)!.title;
  const { columns, without = [], plain } = LAYOUTS[layout];
  return columns.map((column) =>
    column.map((key) => ({
      title: title(key),
      rows: blocks[key].rows.filter((shown) => !shown.key || !without.includes(shown.key)),
      note: plain ? undefined : blocks[key].note,
    })),
  );
}

@Component({
  selector: 'beadle-change-summary',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="summary" [style.--columns]="columns().length">
      @for (column of columns(); track $index) {
        <div class="column">
          @for (block of column; track block.title) {
            <section>
              <h3>{{ block.title }}</h3>
              <dl class="rows">
                @for (row of block.rows; track $index) {
                  <dt>{{ row.term }}</dt>
                  <dd
                    [class.mono]="row.mono && row.value !== null"
                    [class.muted]="row.value === null"
                    [textContent]="row.value ?? 'not set'"
                  ></dd>
                }
              </dl>
              @if (block.note) {
                <p class="note">{{ block.note }}</p>
              }
            </section>
          }
        </div>
      }
      @if (layout() !== 'key') {
        <section class="wide">
          <h3>Planning</h3>
          <div class="plans">
            @for (plan of plans(); track plan.term) {
              <div>
                <h4>{{ plan.term }}</h4>
                <p class="text">{{ plan.value }}</p>
              </div>
            }
          </div>
        </section>
      }
    </div>
  `,
  styles: `
    :host {
      display: block;
    }

    .summary {
      display: grid;
      grid-template-columns: repeat(var(--columns), minmax(0, 1fr));
      gap: 12px 24px;
    }

    .column {
      display: flex;
      flex-direction: column;
      gap: 12px;
    }

    .wide {
      grid-column: 1 / -1;
    }

    h3 {
      margin: 0 0 4px;
      font-size: 14px;
    }

    dd {
      overflow-wrap: anywhere;
      white-space: pre-wrap;
    }

    .plans {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
      gap: 8px 24px;

      h4 {
        margin: 0 0 2px;
        font-size: 13px;
      }
    }

    .text {
      margin: 0;
      font-size: 13px;
      white-space: pre-wrap;
    }

    @media (max-width: 1000px) {
      .summary {
        grid-template-columns: minmax(0, 1fr);
      }
    }
  `,
})
export class ChangeSummary {
  readonly change = input.required<ProductionChange>();
  readonly layout = input.required<SummaryLayout>();

  private readonly lists = inject(ChangeOptionLists);

  protected readonly columns = computed(() =>
    summaryColumns(this.change(), (type) => this.lists.typeLabel(type), this.layout()),
  );
  protected readonly plans = computed(() =>
    PLANS.map((key) => row(`planning.${key}`, this.change().template.planning[key])),
  );
}
