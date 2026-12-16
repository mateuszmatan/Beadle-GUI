import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { UserApi } from '../core/api';
import { BROWSER_NAVIGATION, afterSignOut } from '../core/auth';
import { Notifier } from '../core/notifier';
import { SECTIONS } from '../core/sections';
import { SessionEnd } from '../core/session-end';
import {CurrentUserService} from '../core/current-user.service';

@Component({
  selector: 'beadle-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './app-shell.html',
  styleUrl: './app-shell.scss',
})
export class AppShell {
  private readonly users = inject(UserApi);
  private readonly navigate = inject(BROWSER_NAVIGATION);
  private readonly notifier = inject(Notifier);
  /** Told which page is open, so that the end of the session does not throw away its unsaved changes. */
  protected readonly sessionEnd = inject(SessionEnd);

  private readonly currentUser = inject(CurrentUserService);
  protected readonly user = this.currentUser.user;

  protected readonly sections = computed(() =>
    SECTIONS.filter(section => this.currentUser.hasAny(...section.allowedFor))
  );
}
