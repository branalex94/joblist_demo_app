import { Routes } from '@angular/router';
import { authGuard, notEmployerGuard } from './core/auth/auth.guards';
import { AppShellComponent } from './core/layout/app-shell/app-shell.component';
import { DEFAULT_DESTINATION } from './core/navigation/default-destination';
import { designGuideRoutes } from './design-guide/design-guide.routes';
import { authRoutes } from './features/auth/auth.routes';
import { adminRoutes } from './features/admin/admin.routes';

/** Pantallas de la persona usuaria: comparten la cabecera de navegación global (`AppShellComponent`). */
const shellRoutes: Routes = [
  { path: '', loadComponent: () => import('./features/home/pages/home/home-page.component').then((m) => m.HomePageComponent), title: 'Bolsa de trabajo | Puerto Asís' },
  { path: 'account', loadComponent: () => import('./features/auth/pages/account/account-page.component').then((m) => m.AccountPageComponent), canActivate: [authGuard], title: 'Mi perfil' },
  { path: 'company-verification', loadComponent: () => import('./features/auth/pages/company-verification/company-verification-page.component').then((m) => m.CompanyVerificationPageComponent), canActivate: [authGuard], title: 'Verificación de empresa' },
  { path: 'offers', loadComponent: () => import('./features/offers/pages/offers/offers-page.component').then((m) => m.OffersPageComponent), title: 'Oportunidades' },
  { path: 'offers/:offerId/applications', loadComponent: () => import('./features/applications/pages/employer-applications/employer-applications-page.component').then((m) => m.EmployerApplicationsPageComponent), canActivate: [authGuard], title: 'Postulaciones recibidas' },
  { path: 'offers/:id', loadComponent: () => import('./features/offers/pages/offer-detail/offer-detail-page.component').then((m) => m.OfferDetailPageComponent), title: 'Detalle de oferta' },
  { path: 'publish-offer', loadComponent: () => import('./features/offers/pages/publish-offer/publish-offer-page.component').then((m) => m.PublishOfferPageComponent), canActivate: [authGuard], title: 'Publicar oferta' },
  { path: 'offers/edit/:id', loadComponent: () => import('./features/offers/pages/publish-offer/publish-offer-page.component').then((m) => m.PublishOfferPageComponent), canActivate: [authGuard], title: 'Editar oferta' },
  { path: 'my-offers', loadComponent: () => import('./features/offers/pages/my-offers/my-offers-page.component').then((m) => m.MyOffersPageComponent), canActivate: [authGuard], title: 'Mis ofertas' },
  { path: 'notices', loadComponent: () => import('./features/notices/pages/notices/notices-page.component').then((m) => m.NoticesPageComponent), canActivate: [authGuard], title: 'Mis avisos' },
  { path: 'workers', loadComponent: () => import('./features/profiles/pages/profile-search/profile-search-page.component').then((m) => m.ProfileSearchPageComponent), canActivate: [authGuard], title: 'Buscar trabajadores' },
  { path: 'job-profile', loadComponent: () => import('./features/profiles/pages/job-seeker-profile/job-seeker-profile-page.component').then((m) => m.JobSeekerProfilePageComponent), canActivate: [authGuard], title: 'Perfil laboral' },
  { path: 'my-applications', loadComponent: () => import('./features/applications/pages/my-applications/my-applications-page.component').then((m) => m.MyApplicationsPageComponent), canActivate: [authGuard, notEmployerGuard], title: 'Mis postulaciones' },
];

export const routes: Routes = [
  ...authRoutes,
  ...adminRoutes,
  ...designGuideRoutes,
  { path: '', component: AppShellComponent, children: shellRoutes },
  { path: '**', redirectTo: DEFAULT_DESTINATION.slice(1) },
];
