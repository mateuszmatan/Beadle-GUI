import {ChangeDetectionStrategy, Component, computed, effect, inject, input} from '@angular/core';
import {toObservable, toSignal} from '@angular/core/rxjs-interop';
import {errorMessage} from '../core/errors';
import {Field, Fields, formRevision, optionsOf} from '../shared/fields';
import {FORM_FIELD} from '../ui/form-field';
import {ChangeOptions, ChangesApi, RiskQuestion} from './change-api';
import {ChangeOptionLists} from './change-options';
import {
  ACTION_FIELDS,
  ADMIN_HINTS,
  APPROVAL_FIELDS,
  CLOSING_FIELDS,
  COUNT_FIELDS,
  DOWNTIME_FIELDS,
  Fact,
  jiraProjectsFields,
  PLANNING_FIELDS,
  REQUEST_FIELDS,
  RISK,
  RISK_FIELDS,
  SectionKey,
  SECURE_DEFAULT_FIELDS,
  SECURE_FIELDS,
  TIMING_FIELDS,
  USER_FIELDS,
  EXCLUDED_FROM_ADMIN_TEMPLATE,
  DOWNTIME_DETAILS_FIELDS,

} from './change-sections';
import {MAX_PRIVILEGED_USERS, riskOf, TemplateForm} from './change-template-model';
import {of, switchMap} from 'rxjs';

const LISTED: readonly SectionKey[] = ['request', 'risk'];

function listed(field: Field, options: ChangeOptions | null, aiGeneratedCodes: readonly string[]): Field {
  switch (field.key) {
    case 'category':
      return {...field, options: optionsOf(options?.categories ?? [])};
    case 'type':
      return {...field, options: options?.types ?? []};
    case 'aiGeneratedCode':
      return {...field, options: optionsOf(aiGeneratedCodes)};
    default:
      return field;
  }
}

@Component({
  selector: 'beadle-template-section',
  imports: [FORM_FIELD, Fields],
  changeDetection: ChangeDetectionStrategy.Eager,
  template: `
    @let f = form();
    @switch (section()) {
      @case ('request') {
        <div class="form-fields">
          @for (fact of shownFacts(); track fact.key) {
            <beadle-form-field class="span-6 read-only">
              <beadle-label>{{ fact.label }}</beadle-label>
              <input beadleInput readonly [value]="fact.value ?? ''" />
            </beadle-form-field>
          }
          <beadle-fields [group]="f" [fields]="requestFields()" />
          @if (shows(riskField)) {
            <beadle-form-field class="span-6 read-only">
              <beadle-label>{{ riskField.label }}</beadle-label>
              <input beadleInput readonly [value]="risk() ?? ''" />
              <beadle-hint>{{ riskField.hint }}</beadle-hint>
            </beadle-form-field>
          }
          <beadle-fields [group]="f" [fields]="closingFields" />
        </div>
      }
      @case ('jira') {
        <div class="form-fields stacked">
          <beadle-fields [group]="f" [fields]="jiraFields()" />
        </div>
      }
      @case ('approvals') {
        <div class="form-fields stacked">
          <beadle-fields [group]="f.controls.approvers" [fields]="approvalFields" />
        </div>
      }
      @case ('schedule') {
        <div class="form-fields">
          <beadle-fields [group]="f.controls.timing" [fields]="timingFields" />
          <beadle-fields [group]="f" [fields]="downtimeFields" />
          @if (f.controls.downtime.value === true) {
            <beadle-fields [group]="f" [fields]="downtimeDuration" />
          }
        </div>
      }
      @case ('planning') {
        <div class="form-fields">
          <beadle-fields [group]="f.controls.planning" [fields]="planningFields" />
        </div>
      }
      @case ('privileged') {
        <div class="form-fields">
          <beadle-fields [group]="f.controls.privilegedAccess" [fields]="countFields" />
        </div>
        @if (accounts().length) {
          <div class="form-fields accounts">
            @for (user of accounts(); track user; let i = $index) {
              <beadle-fields [group]="user" [fields]="userRows[i]" />
            }
            <beadle-fields [group]="f.controls.privilegedAccess" [fields]="actionFields" />
          </div>
        }
      }
      @case ('risk') {
        <div class="form-fields">
          <beadle-fields [group]="f.controls.riskAssessment" [fields]="riskFields()" />
        </div>
      }
      @case ('secure') {
        <div class="form-fields">
          @if (!admin()) {
            <beadle-fields [group]="f" [fields]="secureFields" />
          }
          <beadle-fields [group]="f.controls.secureCoding" [fields]="secureCodingFields()" />
        </div>
      }
    }
    @for (failed of failedLists(); track failed.name) {
      <div class="lists-error" role="alert">
        <p class="choice-error">
          {{ failed.name }} could not be loaded: {{ errorMessage(failed.list.error()) }}
        </p>
        <button type="button" class="btn btn-link" (click)="failed.list.reload()">Try again</button>
      </div>
    }
  `,
  styles: `
    :host {
      display: block;
    }

    .accounts {
      padding-top: 2px;
    }

    .lists-error {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0 8px;
    }
  `,
})
export class ChangeTemplateSection {
  readonly form = input.required<TemplateForm>();
  readonly section = input.required<SectionKey>();
  readonly facts = input<readonly Fact[]>([]);
  readonly admin = input(false);
  /** The keys of the facts and request fields the page leaves out; the form keeps their values. */
  readonly hidden = input<readonly string[]>([]);

  private readonly api = inject(ChangesApi);
  private readonly lists = inject(ChangeOptionLists);

  private readonly projects = toSignal(
    toObservable(this.section).pipe(
      switchMap((section) => (section === 'jira' ? this.api.projects() : of([]))),
    ),
    {initialValue: []},
  );

  protected readonly errorMessage = errorMessage;
  protected readonly closingFields = CLOSING_FIELDS;
  protected readonly jiraFields = computed(() => jiraProjectsFields(this.projects()));
  protected readonly approvalFields = APPROVAL_FIELDS;
  protected readonly timingFields = TIMING_FIELDS;
  protected readonly downtimeFields = DOWNTIME_FIELDS;
  protected readonly downtimeDuration = DOWNTIME_DETAILS_FIELDS;
  protected readonly planningFields = PLANNING_FIELDS;
  protected readonly countFields = COUNT_FIELDS;
  protected readonly actionFields = ACTION_FIELDS;
  protected readonly userRows = Array.from({length: MAX_PRIVILEGED_USERS}, (_, index) =>
    USER_FIELDS.map((field) => ({...field, label: `${field.label} ${index + 1}`})),
  );
  protected readonly secureFields = SECURE_FIELDS;
  protected readonly secureCodingFields = computed(() =>
    this.admin()
      ? SECURE_DEFAULT_FIELDS
      : SECURE_DEFAULT_FIELDS.map((field) => ({...field, readonly: true})),
  );
  protected readonly riskField = RISK;

  protected readonly shownFacts = computed(() => this.facts().filter((fact) => this.shows(fact)));
  /** No choice, the choices ProTech lists, and the value the form started with even if ProTech lists it no more. */
  private readonly aiGeneratedCodes = computed(() => [
    ...new Set(['', ...this.lists.aiGeneratedCodes(), this.form().controls.aiGeneratedCode.defaultValue]),
  ]);
  protected readonly requestFields = computed(() => {
    const options = this.lists.options();
    const hints = this.admin() ? ADMIN_HINTS : {};
    const aiGeneratedCodes = this.aiGeneratedCodes();

    return REQUEST_FIELDS.filter((field) => this.shows(field)).map((field) => {
      const hint = hints[field.key];
      return listed(hint ? {...field, hint} : field, options, aiGeneratedCodes);
    });
  });
  protected readonly riskFields = computed(() => {
    const lists = this.lists.options()?.risk;
    return RISK_FIELDS.map((field) => ({
      ...field,
      options: optionsOf(lists?.[field.key as RiskQuestion] ?? []),
    }));
  });
  protected readonly failedLists = computed(() => {
    const section = this.section();
    return [
      {name: 'The lists of the ProTech fields', list: this.lists.loaded, shown: LISTED.includes(section)},
      {name: 'The choices of AI generated code', list: this.lists.aiGeneratedCode, shown: section === 'request'},
    ].filter(({list, shown}) => shown && list.error());
  });

  private readonly riskRevision = formRevision(() => this.form().controls.riskAssessment);
  private readonly accessRevision = formRevision(() => this.form().controls.privilegedAccess);

  protected readonly risk = computed(() => {
    this.riskRevision();
    const lists = this.lists.options()?.risk;
    return lists ? riskOf(this.form().controls.riskAssessment.getRawValue(), lists) : null;
  });
  protected readonly accounts = computed(() => {
    this.accessRevision();
    return [...this.form().controls.privilegedAccess.controls.users.controls];
  });

  constructor() {
    effect(() => {
      if (this.section() === 'request') {
        this.lists.askAiGeneratedCode();
      }
    });
  }

  protected shows(item: {key: string}): boolean {
    return (
      !this.hidden().includes(item.key) &&
      !(this.admin() && EXCLUDED_FROM_ADMIN_TEMPLATE.includes(item.key))
    );
  }
}
