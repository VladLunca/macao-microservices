import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { Session } from './session';

export const signedIn: CanActivateFn = (_route, state) =>
  inject(Session).token() !== null ||
  inject(Router).createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });

export const signedOut: CanActivateFn = () =>
  inject(Session).token() === null || inject(Router).createUrlTree(['/rooms']);
