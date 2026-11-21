import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { UserApplicationsSectionComponent } from '../user-applications-section/user-applications-section.component';
import { UserNoticesSectionComponent } from '../user-notices-section/user-notices-section.component';
import { UserOffersSectionComponent } from '../user-offers-section/user-offers-section.component';
import { UserProfileSectionComponent } from '../user-profile-section/user-profile-section.component';

interface QuickAccess { label: string; path: string; }

/** Página de inicio de quien tiene sesión: cuatro secciones que cargan por separado y los accesos rápidos. */
@Component({
  selector: 'app-user-dashboard',
  standalone: true,
  imports: [
    RouterLink, UserOffersSectionComponent, UserApplicationsSectionComponent,
    UserProfileSectionComponent, UserNoticesSectionComponent,
  ],
  templateUrl: './user-dashboard.component.html',
  styleUrl: './user-dashboard.component.css',
})
export class UserDashboardComponent {
  protected readonly quickAccess: readonly QuickAccess[] = [
    { label: 'Publicar oferta', path: '/publish-offer' },
    { label: 'Verificar mi empresa', path: '/company-verification' },
    { label: 'Buscar trabajadores', path: '/workers' },
  ];
}
