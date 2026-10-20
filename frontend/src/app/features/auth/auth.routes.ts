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
];
