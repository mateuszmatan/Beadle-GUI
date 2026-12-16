import {inject} from '@angular/core';
import {CanMatchFn, Router} from '@angular/router';
import {CurrentUserService} from './current-user.service';
import {UserRole} from './models';

export function requireAny(...roles: UserRole[]): CanMatchFn {
  return () => {
    const currentUser = inject(CurrentUserService);
    const router = inject(Router);
    return currentUser.hasAny(...roles) ? true : router.createUrlTree(['/changes']);
  }
}
