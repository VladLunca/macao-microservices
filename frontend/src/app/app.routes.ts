import { Routes } from '@angular/router';
import { signedIn, signedOut } from './core/guards';

export const routes: Routes = [
  {
    path: 'login',
    canActivate: [signedOut],
    title: 'Log in | Macao',
    loadComponent: () => import('./auth/login').then((m) => m.Login),
  },
  {
    path: 'rooms',
    canActivate: [signedIn],
    title: 'Rooms | Macao',
    loadComponent: () => import('./lobby/rooms').then((m) => m.Rooms),
  },
  {
    path: 'rooms/:roomId',
    canActivate: [signedIn],
    title: 'Room | Macao',
    loadComponent: () => import('./lobby/room-page').then((m) => m.RoomPage),
  },
  {
    path: 'games/:gameId',
    canActivate: [signedIn],
    title: 'Game | Macao',
    loadComponent: () => import('./game/table').then((m) => m.Table),
  },
  { path: '**', redirectTo: 'rooms' },
];
