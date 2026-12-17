import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { aiGeneratedCodes, changeOptions } from '../testing/change-fixtures';
import { ChangeOptionLists } from './change-options';

describe('ChangeOptionLists', () => {
  let http: HttpTestingController;
  let lists: ChangeOptionLists;

  const settle = () => new Promise((resolve) => setTimeout(resolve));

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    lists = TestBed.inject(ChangeOptionLists);
    TestBed.tick();
  });

  it('loads the lists once and names the change types by them', async () => {

    expect(lists.options()).toBeNull();
    expect(lists.typeLabel('BUSINESS_CRITICAL')).toBe('BUSINESS_CRITICAL');
    http.expectOne('/api/changes/options').flush(changeOptions());
    await settle();

    expect(lists.options()?.categories).toContain('Data Amendment');
    expect(lists.typeLabel('BUSINESS_CRITICAL')).toBe('Business Critical');
    http.verify();
  });

  it('asks ProTech for the choices of AI generated code once they are asked for, and only once', async () => {
    const choices = '/api/lookups/ai-generated-code';
    http.expectOne('/api/changes/options').flush(changeOptions());
    await settle();
    http.expectNone(choices);
    expect(lists.aiGeneratedCodes()).toEqual([]);

    lists.askAiGeneratedCode();
    TestBed.tick();
    lists.askAiGeneratedCode();
    TestBed.tick();
    http.expectOne(choices).flush(aiGeneratedCodes());
    await settle();

    expect(lists.aiGeneratedCodes()).toEqual(['No', 'Yes - less than 50%', 'Yes - 50% or more']);
    http.verify();
  });
});
