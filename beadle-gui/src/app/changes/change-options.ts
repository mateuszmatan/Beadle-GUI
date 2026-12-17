import { Injectable, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { LookupsApi } from '../core/api';
import { ChangeOptions, ChangeType, ChangesApi, labelOf } from './change-api';

@Injectable({ providedIn: 'root' })
export class ChangeOptionLists {
  private readonly api = inject(ChangesApi);
  private readonly lookups = inject(LookupsApi);
  private readonly aiGeneratedCodeAsked = signal(false);

  readonly loaded = rxResource({ stream: () => this.api.options() });
  readonly options = computed<ChangeOptions | null>(() =>
    this.loaded.hasValue() ? this.loaded.value() : null,
  );
  /** The choices of the ProTech field AI generated code, loaded once {@link askAiGeneratedCode} asked for them. */
  readonly aiGeneratedCode = rxResource({
    params: () => this.aiGeneratedCodeAsked() || undefined,
    stream: () => this.lookups.find('ai-generated-code', ''),
  });
  readonly aiGeneratedCodes = computed(() =>
    this.aiGeneratedCode.hasValue() ? this.aiGeneratedCode.value().map((item) => item.value) : [],
  );

  typeLabel(type: ChangeType): string {
    return labelOf(this.options()?.types ?? [], type);
  }

  /** Only the request details show AI generated code, so they ask for its choices; the other pages do without. */
  askAiGeneratedCode(): void {
    this.aiGeneratedCodeAsked.set(true);
  }
}
