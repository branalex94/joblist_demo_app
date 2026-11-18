import { Routes } from '@angular/router';
import { authGuard } from './core/auth/auth.guards';
import { DEFAULT_DESTINATION } from './core/navigation/default-destination';
import { DesignGuideComponent } from './design-guide/design-guide.component';
import { authRoutes } from './features/auth/auth.routes';
import { adminRoutes } from './features/admin/admin.routes';

export const routes: Routes = [
  { path: '', component: DesignGuideComponent, title: 'Bolsa de trabajo | Puerto Asís' },
  ...authRoutes,
  ...adminRoutes,
  { path: 'account', loadComponent: () => import('./features/auth/pages/account/account-page.component').then((m) => m.AccountPageComponent), canActivate: [authGuard], title: 'Mi perfil' },
  { path: 'company-verification', loadComponent: () => import('./features/auth/pages/company-verification/company-verification-page.component').then((m) => m.CompanyVerificationPageComponent), canActivate: [authGuard], title: 'Verificación de empresa' },
  { path: 'offers', loadComponent: () => import('./features/offers/pages/offers/offers-page.component').then((m) => m.OffersPageComponent), title: 'Oportunidades' },
  { path: 'offers/:offerId/applications', loadComponent: () => import('./features/applications/pages/employer-applications/employer-applications-page.component').then((m) => m.EmployerApplicationsPageComponent), canActivate: [authGuard], title: 'Postulaciones recibidas' },
  { path: 'offers/:id', loadComponent: () => import('./features/offers/pages/offer-detail/offer-detail-page.component').then((m) => m.OfferDetailPageComponent), title: 'Detalle de oferta' },
  { path: 'publish-offer', loadComponent: () => import('./features/offers/pages/publish-offer/publish-offer-page.component').then((m) => m.PublishOfferPageComponent), canActivate: [authGuard], title: 'Publicar oferta' },
  { path: 'offers/edit/:id', loadComponent: () => import('./features/offers/pages/publish-offer/publish-offer-page.component').then((m) => m.PublishOfferPageComponent), canActivate: [authGuard], title: 'Editar oferta' },
  { path: 'workers', loadComponent: () => import('./features/profiles/pages/profile-search/profile-search-page.component').then((m) => m.ProfileSearchPageComponent), canActivate: [authGuard], title: 'Buscar trabajadores' },
  { path: 'job-profile', loadComponent: () => import('./features/profiles/pages/job-seeker-profile/job-seeker-profile-page.component').then((m) => m.JobSeekerProfilePageComponent), canActivate: [authGuard], title: 'Perfil laboral' },
  { path: 'my-applications', loadComponent: () => import('./features/applications/pages/my-applications/my-applications-page.component').then((m) => m.MyApplicationsPageComponent), canActivate: [authGuard], title: 'Mis postulaciones' },
  { path: '**', redirectTo: DEFAULT_DESTINATION.slice(1) },
];
