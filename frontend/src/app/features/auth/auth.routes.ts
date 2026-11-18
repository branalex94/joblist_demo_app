import { Routes } from '@angular/router';
import { guestGuard } from '../../core/auth/auth.guards';

export const authRoutes: Routes = [
  {
    path: 'login',
    loadComponent: () => import('./pages/login/login-page.component').then((module) => module.LoginPageComponent),
    canActivate: [guestGuard],
    title: 'Iniciar sesión',
  },
  {
    path: 'register',
    loadComponent: () => import('./pages/register/register-page.component').then((module) => module.RegisterPageComponent),
    canActivate: [guestGuard],
    title: 'Crear cuenta',
  },
  {
    path: 'recovery',
    loadComponent: () => import('./pages/recovery-request/recovery-request-page.component').then((module) => module.RecoveryRequestPageComponent),
    canActivate: [guestGuard],
    title: 'Recuperar contraseña',
  },
  {
    path: 'recovery/confirm',
    loadComponent: () => import('./pages/recovery-confirm/recovery-confirm-page.component').then((module) => module.RecoveryConfirmPageComponent),
    canActivate: [guestGuard],
    title: 'Nueva contraseña',
  },
];
