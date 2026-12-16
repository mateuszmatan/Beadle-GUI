import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  Signal,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Dialog } from '@angular/cdk/dialog';
import { AbstractControl, FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { SvgIconComponent } from 'angular-svg-icon';
import { BeadleCheckbox } from '../ui/checkbox';
import { FORM_FIELD } from '../ui/form-field';
import { LookupKind } from '../core/models';
import { filled } from './form-controls';
import { errorText } from './form-errors';
import { capitalized } from './formatting';
import { Lookup, openLookup, pickInto } from './lookup-dialog';
import {HelpHintComponent} from './help-hint.component';

export interface FieldOption {
  value: unknown;
  label: string;
}

export interface Field {
  key: string;
  label: string;
  kind?: 'text' | 'area' | 'number' | 'select' | 'check';
  span?: number;
  code?: string;
  hint?: string;
  placeholder?: string;
  error?: string;
  mono?: boolean;
  type?: string;
  maxLength?: number;
  options?: readonly FieldOption[];
  multiple?: boolean;
  min?: number;
  max?: number;
  step?: number;
  readonly?: boolean;
  lookup?: Lookup;
  labelHint?: string | null;
}

/** The options of a select: values that are their own labels, or labels by value. */
export const optionsOf = (
  labels: readonly string[] | Record<string, string> = [],
): FieldOption[] =>
  Array.isArray(labels)
    ? labels.map((value) => ({ value, label: value }))
    : Object.entries(labels).map(([value, label]) => ({ value, label }));

type More = Partial<Field>;

const of = (key: string, label: string, code: string, span: number, more: More): Field => ({
  key,
  label,
  span,
  ...(code ? { code } : {}),
  ...more,
});

export const line = (key: string, label: string, code = '', span = 6, more: More = {}) =>
  of(key, label, code, span, more);

export const mono = (key: string, label: string, code = '', span = 6, more: More = {}) =>
  of(key, label, code, span, { mono: true, ...more });

export const area = (key: string, label: string, code = '', span = 6, more: More = {}) =>
  of(key, label, code, span, { kind: 'area', ...more });

export const check = (key: string, label: string, code = '', span = 12, more: More = {}) =>
  of(key, label, code, span, { kind: 'check', ...more });

export const count = (key: string, label: string, code = '', span = 6, more: More = {}) =>
  of(key, label, code, span, { kind: 'number', ...more });

export const find = (kind: LookupKind, more: Omit<Lookup, 'kind'> = {}): More => ({
  lookup: { kind, ...more },
});

export const choice = (
  key: string,
  label: string,
  options: readonly FieldOption[],
  code = '',
  span = 6,
  more: More = {},
) => of(key, label, code, span, { kind: 'select', options, ...more });

const ESCAPED: Record<string, string> = { '&': '&amp;', '<': '&lt;', '>': '&gt;' };

export function chips(text: string): string {
  return text
    .replace(/[&<>]/g, (character) => ESCAPED[character])
    .replace(/`([^`]+)`/g, '<code>$1</code>');
}

export function formRevision(form: () => AbstractControl): Signal<number> {
  const revision = signal(0);
  effect((onCleanup) => {
    const subscription = form().events.subscribe(() => revision.update((value) => value + 1));
    onCleanup(() => subscription.unsubscribe());
  });
  return revision;
}

@Component({
  selector: 'beadle-fields',
  imports: [ReactiveFormsModule, SvgIconComponent, BeadleCheckbox, FORM_FIELD, HelpHintComponent],
  changeDetection: ChangeDetectionStrategy.Eager,
  template: `
    @for (field of fields(); track field.key) {
      @let control = controlOf(field);
      @let mandatory = required(control);
      @if (field.kind === 'check') {
        <beadle-checkbox [class]="span(field, 12)" [formControl]="control">
          <span [innerHTML]="label(field)"></span>
        </beadle-checkbox>
      } @else {
        <beadle-form-field [class]="span(field, 6)" [class.read-only]="field.readonly">
          <beadle-label>{{ field.label }}</beadle-label>
          @if (field.labelHint) {
            <beadle-help-hint [text]="field.labelHint" />
          }
          @switch (field.kind) {
            @case ('area') {
              <textarea
                beadleInput
                rows="2"
                spellcheck="false"
                [formControl]="control"
                [required]="mandatory"
                [class.mono]="field.mono"
                [placeholder]="field.placeholder ?? ''"
              ></textarea>
            }
            @case ('select') {
              @if (field.multiple) {
                <select beadleInput multiple [formControl]="control" [required]="mandatory">
                  @for (option of field.options; track option.label) {
                    <option [ngValue]="option.value">{{ option.label }}</option>
                  }
                </select>
              } @else {
                <select beadleInput [formControl]="control" [required]="mandatory">
                  @for (option of field.options; track option.label) {
                    <option [ngValue]="option.value">{{ option.label }}</option>
                  }
                </select>
              }
            }
            @case ('number') {
              <input
                beadleInput
                type="number"
                [formControl]="control"
                [required]="mandatory"
                [attr.min]="field.min"
                [attr.max]="field.max"
                [attr.step]="field.step"
              />
            }
            @default {
              <input
                beadleInput
                autocomplete="off"
                [formControl]="control"
                [required]="mandatory"
                [class.mono]="field.mono"
                [placeholder]="field.placeholder ?? ''"
                [type]="field.type ?? 'text'"
                [attr.maxlength]="field.maxLength"
                [readonly]="field.readonly"
              />
            }
          }
          @if (field.lookup; as lookup) {
            <button
              beadleSuffix
              type="button"
              class="btn btn-link btn-icon lookup"
              [attr.aria-label]="'Find ' + field.label"
              (click)="find(field, lookup)"
            >
              <svg-icon name="search" />
            </button>
          }
          @if (field.code || field.hint) {
            <beadle-hint><span [innerHTML]="hint(field)"></span></beadle-hint>
          }
          <beadle-error>{{ errorText(control, field.error) }}</beadle-error>
        </beadle-form-field>
      }
    }
  `,
  styles: `
    :host {
      display: contents;
    }

    select[multiple] option:checked {
      background: linear-gradient(var(--beadle-navy), var(--beadle-navy));
      color: #fff;
    }
  `,
})
export class Fields {
  readonly group = input.required<AbstractControl>();
  readonly fields = input.required<readonly Field[]>();

  private readonly dialog = inject(Dialog);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly errorText = errorText;

  protected find(field: Field, lookup: Lookup): void {
    openLookup(this.dialog, { kind: lookup.kind, label: field.label })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((item) => {
        if (item) {
          pickInto(this.group(), field.key, lookup, item);
        }
      });
  }

  protected controlOf(field: Field): FormControl {
    return this.group().get(field.key) as FormControl;
  }

  protected required(control: AbstractControl): boolean {
    return control.hasValidator(filled) || control.hasValidator(Validators.required);
  }

  protected span(field: Field, fallback: number): string {
    const span = field.span ?? fallback;
    return span ? `span-${span}` : '';
  }

  protected label(field: Field): string {
    return field.code
      ? `${chips(field.label)} (${chips('`' + field.code + '`')})`
      : chips(field.label);
  }

  protected hint(field: Field): string {
    const code = field.code ? chips(`\`${field.code}\``) : '';
    const hint = field.hint ? chips(capitalized(field.hint)) : '';
    return code && hint ? `${hint} · ${code}` : hint || code;
  }
}
