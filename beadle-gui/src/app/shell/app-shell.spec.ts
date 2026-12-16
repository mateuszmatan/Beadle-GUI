import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import {Component, signal} from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { BROWSER_NAVIGATION } from '../core/auth';
import { Notifier } from '../core/notifier';
import { SECTIONS } from '../core/sections';
import { SessionEnd } from '../core/session-end';
import { text, toast } from '../testing/dom';
import { AppShell } from './app-shell';
import {CurrentUserService} from '../core/current-user.service';
import {SignedInUser} from '../core/models';

@Component({ template: '' })
class Blank {}

describe('AppShell', () => {
  let fixture: ComponentFixture<AppShell>;
  let http: HttpTestingController;
  let navigate: ReturnType<typeof vi.fn>;
  const userSignal = signal<SignedInUser | null>(null);

  beforeEach(async () => {
    navigate = vi.fn();
    userSignal.set({name: 'Mateusz Matan', email: null, roles: []})
    const currentUserMock = {
      user: userSignal.asReadonly(),
      load: () => Promise.resolve(),
      hasAny: () => true
    };
    TestBed.configureTestingModule({
      imports: [AppShell],
      providers: [
        provideRouter([{path: '**', component: Blank}]),
        provideHttpClient(),
        provideHttpClientTesting(),
        {provide: BROWSER_NAVIGATION, useValue: navigate},
        {provide: CurrentUserService, useValue: currentUserMock},
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AppShell);
    fixture.detectChanges();
  });

  afterEach(() => {
    http.verify();
    TestBed.inject(Notifier).dismiss();
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const links = () => [...page().querySelectorAll<HTMLAnchorElement>('nav.menu a')];
  const active = () =>
    links()
      .filter((link) => link.classList.contains('active'))
      .map(text);
  const userName = () => page().querySelector<HTMLElement>('.account .user-name');

  it('tells the end of the session which page is open, so it can keep the unsaved changes of that page', async () => {
    const sessionEnd = TestBed.inject(SessionEnd);
    const shown = vi.spyOn(sessionEnd, 'shown');
    const hidden = vi.spyOn(sessionEnd, 'hidden');
    TestBed.inject(Router).resetConfig([
      { path: 'changes', component: Blank },
      { path: 'admin', component: Blank },
    ]);

    await TestBed.inject(Router).navigateByUrl('/changes');
    await fixture.whenStable();
    const orders = shown.mock.lastCall?.[0];
    await TestBed.inject(Router).navigateByUrl('/admin');
    await fixture.whenStable();

    expect(orders).toBeInstanceOf(Blank);
    expect(hidden).toHaveBeenCalledWith(orders);
    expect(shown.mock.lastCall?.[0]).toBeInstanceOf(Blank);
    expect(shown.mock.lastCall?.[0]).not.toBe(orders);
  });

  it('names Beadle in its header and links every section in order', async () => {
    expect(page().querySelector('.brand-name')?.textContent).toBe('BBH Beadle');
    expect(page().querySelector('.brand')?.getAttribute('href')).toBe('/');
    expect(links().map(text)).toEqual(['Changes', 'New Change', 'Admin', 'Action History']);
    expect(links().map((link) => link.getAttribute('href'))).toEqual(SECTIONS.map((s) => s.path));
    expect(page().querySelector('header svg-icon, header svg')).toBeNull();
    expect(text(page().querySelector('header'))).not.toContain(SECTIONS[0].description);
  });

  it.each([
    ['/changes/4/edit', 'Changes'],
    ['/new-change', 'New Change'],
    ['/admin/products/2', 'Admin'],
    ['/action-history', 'Action History'],
  ])('marks the section of %s', async (url, label) => {
    await TestBed.inject(Router).navigateByUrl(url);
    await fixture.whenStable();

    expect(active()).toEqual([label]);
    expect(
      links()
        .find((link) => text(link) === label)
        ?.getAttribute('aria-current'),
    ).toBe('page');
  });

  it('has an empty footer apart from the year mark', async () => {
    expect(page().querySelector('footer')?.textContent?.trim()).toBe('BBH 2026');
  });

  it('shows the signed-in user once Beadle has named them', async () => {
    userSignal.set(null)
    await fixture.whenStable();
    expect(page().querySelector('.account')).toBeNull();
    userSignal.set({name: 'Ann Smith', email: 'ann.smith@bbh.com', roles: []})
    await fixture.whenStable();
    expect(text(userName())).toBe('Ann Smith');
    expect(userName()?.getAttribute('title')).toBe('ann.smith@bbh.com');
  });

  it('shows the name without a title when Beadle knows no email address', async () => {
    expect(text(userName())).toBe('Mateusz Matan');
    expect(userName()?.hasAttribute('title')).toBe(false);
  });
});
