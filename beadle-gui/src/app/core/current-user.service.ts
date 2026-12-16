import {inject, Injectable, signal} from '@angular/core';
import {UserApi} from './api';
import {SignedInUser, UserRole} from './models';
import {firstValueFrom} from 'rxjs';

@Injectable({
  providedIn: 'root',
})
export class CurrentUserService {

  private readonly users = inject(UserApi);
  private readonly _user = signal<SignedInUser | null>(null);
  readonly user = this._user.asReadonly();

  load(): Promise<void> {
    return firstValueFrom(this.users.me()).then(u => this._user.set(u))
  }

  hasAny(...required: UserRole[]): boolean {
    const roles = this._user()?.roles ?? [];
    return required.some(r => roles.indexOf(r) !== -1);
  }
}
