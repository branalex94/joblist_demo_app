import { Routes } from '@angular/router';

/**
 * Ruta de la guía de diseño, solo para las compilaciones que no son de producción. El build de producción
 * reemplaza este archivo por `design-guide.routes.production.ts`, de modo que la guía no entra en el paquete.
 */
export const designGuideRoutes: Routes = [
  {
    path: 'design-guide',
    loadComponent: () => import('./design-guide.component').then((m) => m.DesignGuideComponent),
    title: 'Guía de diseño',
  },
];
