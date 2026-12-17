import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormControl, Validators } from '@angular/forms';
import { buttonOf, enter, errorOf, fieldOf, text } from '../testing/dom';
import { fits } from './change-model';
import { ChangeTexts } from './change-texts';

const GENERATED = { shortDescription: 'CertScanner 4.2', description: 'Release of CertScanner.' };

@Component({
  imports: [ChangeTexts],
  template: `
    <beadle-change-texts
      [shortDescription]="shortDescription"
      [description]="description"
      [generated]="generated()"
    />
  `,
})
class Host {
  readonly shortDescription = new FormControl(GENERATED.shortDescription, {
    nonNullable: true,
    validators: [Validators.required, fits(160)],
  });
  readonly description = new FormControl(GENERATED.description, { nonNullable: true });
  readonly generated = signal<typeof GENERATED | null>(null);
}

describe('ChangeTexts', () => {
  let fixture: ComponentFixture<Host>;

  const page = () => fixture.nativeElement as HTMLElement;
  const counter = (label: string) => text(fieldOf(page(), label)?.querySelector('.length-hint'));

  function type(label: string, value: string) {
    enter(page(), label, value);
    fixture.detectChanges();
  }

  beforeEach(() => {
    fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
  });

  it('counts the length of the texts in bytes, as ProTech and the checks do', () => {
    expect(
      [...page().querySelectorAll('beadle-form-field')].map(
        (field) => !!field.querySelector('.required-marker'),
      ),
    ).toEqual([true, true]);
    type('Short description', 'Überweisung – 4.2');
    type('Description', 'Ü');
    expect(counter('Short description')).toBe('20 / 160');
    expect(counter('Description')).toBe('2 / 4000');

    type('Short description', 'é'.repeat(80) + 'x');
    fieldOf(page(), 'Short description')!.querySelector('input')!.dispatchEvent(new Event('blur'));
    fixture.detectChanges();
    expect(counter('Short description')).toBe('');
    expect(errorOf(page(), 'Short description')).not.toBe('');
  });

  it('regenerates a text the user changed, each with its own button under its field', () => {
    const host = fixture.componentInstance;
    const buttons = () => [...page().querySelectorAll('button')].map(text);
    host.generated.set(GENERATED);
    fixture.detectChanges();
    expect(buttons()).toEqual([]);

    type('Description', 'Mine');
    expect(buttons()).toEqual(['Regenerate description']);
    type('Short description', 'Mine too');
    expect(buttons()).toEqual(['Regenerate short description', 'Regenerate description']);
    const regenerate = buttonOf(page(), 'Regenerate short description');
    expect(regenerate.className).toBe('btn btn-outline-primary regenerate');
    expect(regenerate.type).toBe('button');
    expect(regenerate.previousElementSibling).toBe(fieldOf(page(), 'Short description'));

    const latest = { ...GENERATED, description: 'Release of CertScanner 4.2.' };
    host.generated.set(latest);
    fixture.detectChanges();
    buttonOf(page(), 'Regenerate description').click();
    fixture.detectChanges();
    expect([host.description.value, host.description.pristine]).toEqual([latest.description, true]);
    expect([host.shortDescription.value, host.shortDescription.dirty]).toEqual(['Mine too', true]);
    expect(buttons()).toEqual(['Regenerate short description']);

    regenerate.click();
    fixture.detectChanges();
    expect(host.shortDescription.value).toBe(GENERATED.shortDescription);
    expect(host.shortDescription.pristine).toBe(true);
    expect(buttons()).toEqual([]);
  });

  it('offers no regeneration without a generated text, as on a change ProTech holds', () => {
    type('Short description', 'Mine');
    type('Description', 'Mine');

    expect(page().querySelector('button')).toBeNull();
  });
});
