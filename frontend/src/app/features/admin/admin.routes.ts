import { Routes } from '@angular/router';
import { adminGuard } from '../../core/auth/auth.guards';
export const adminRoutes:Routes=[
  {path:'admin/offers',loadComponent:()=>import('./pages/offers/admin-offers-page.component').then(m=>m.AdminOffersPageComponent),canActivate:[adminGuard],title:'Moderar ofertas'},
  {path:'admin/reports',loadComponent:()=>import('./pages/reports/admin-reports-page.component').then(m=>m.AdminReportsPageComponent),canActivate:[adminGuard],title:'Reportes'},
  {path:'admin/users',loadComponent:()=>import('./pages/users/admin-users-page.component').then(m=>m.AdminUsersPageComponent),canActivate:[adminGuard],title:'Usuarios'},
  {path:'admin/categories',loadComponent:()=>import('./pages/categories/admin-categories-page.component').then(m=>m.AdminCategoriesPageComponent),canActivate:[adminGuard],title:'Categorías'},
  {path:'admin/company-verifications',loadComponent:()=>import('./pages/company-verifications/admin-company-verifications-page.component').then(m=>m.AdminCompanyVerificationsPageComponent),canActivate:[adminGuard],title:'Verificación de empresas'},
];
