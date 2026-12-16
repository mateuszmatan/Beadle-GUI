import { DEFAULT_DIALOG_CONFIG, Dialog, DialogRef } from '@angular/cdk/dialog';
import { ApplicationInitStatus, Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import {
  ActivatedRouteSnapshot,
  Router,
  RouterStateSnapshot,
  TitleStrategy,
  provideRouter,
} from '@angular/router';
import { SvgIconRegistryService } from 'angular-svg-icon';
import { Observable, firstValueFrom, of } from 'rxjs';
import { ConfirmDialog } from '../shared/confirm-dialog';
import { routes } from '../app.routes';
import { appConfig } from './app-config';
import { AppTitleStrategy } from './title-strategy';
import { HasUnsavedChanges, unsavedChangesGuard } from './unsaved-changes';
import {CurrentUserService} from './current-user.service';

@Component({ template: '' })
class Blank {}

describe('AppTitleStrategy', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'titled', title: 'Edit product', component: Blank },
          { path: 'untitled', component: Blank },
        ]),
        { provide: TitleStrategy, useClass: AppTitleStrategy },
      ],
    });
  });

  it('puts the page title before the name of the app', async () => {
    const router = TestBed.inject(Router);

    await router.navigateByUrl('/titled');
    expect(TestBed.inject(Title).getTitle()).toBe('Edit product · BBH Beadle');

    await router.navigateByUrl('/untitled');
    expect(TestBed.inject(Title).getTitle()).toBe('BBH Beadle');
  });
});

describe('unsavedChangesGuard', () => {
  const page = (unsaved: boolean): HasUnsavedChanges => ({ hasUnsavedChanges: () => unsaved });

  function guard(unsaved: boolean) {
    return TestBed.runInInjectionContext(() =>
      unsavedChangesGuard(
        page(unsaved),
        {} as ActivatedRouteSnapshot,
        {} as RouterStateSnapshot,
        {} as RouterStateSnapshot,
      ),
    );
  }

  it('lets the page go when nothing is unsaved', () => {
    expect(guard(false)).toBe(true);
  });

  it('asks before discarding changes and stays unless the user confirms', async () => {
    const open = vi
      .spyOn(TestBed.inject(Dialog), 'open')
      .mockReturnValueOnce({ closed: of(true) } as unknown as DialogRef<unknown>)
      .mockReturnValueOnce({ closed: of(undefined) } as unknown as DialogRef<unknown>);

    expect(await firstValueFrom(guard(true) as Observable<boolean>)).toBe(true);
    expect(await firstValueFrom(guard(true) as Observable<boolean>)).toBe(false);
    expect(open).toHaveBeenCalledWith(ConfirmDialog, {
      data: expect.objectContaining({ title: 'Discard your changes?', danger: true }),
    });
  });
});

describe('appConfig', () => {
  it('routes the sections, sets the title strategy, square dialogs and registers the icons', async () => {
    const currentUserMock = {
      load: () => Promise.resolve(),
      hasAny: () => true
    };
    TestBed.configureTestingModule({
      providers: [...appConfig.providers, {provide: CurrentUserService, useValue: currentUserMock}]}
    );
    await TestBed.inject(ApplicationInitStatus).donePromise;

    expect(TestBed.inject(Router).config).toEqual(routes);
    expect(TestBed.inject(TitleStrategy)).toBeInstanceOf(AppTitleStrategy);
    expect(TestBed.inject(DEFAULT_DIALOG_CONFIG)).toEqual(
      expect.objectContaining({ panelClass: 'beadle-dialog' }),
    );
    const svg = await firstValueFrom(
      TestBed.inject(SvgIconRegistryService).getSvgByName('search')!,
    );
    expect(svg?.tagName.toLowerCase()).toBe('svg');
  });
});
