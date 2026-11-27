import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ReporterAccountService } from '../../../../core/moderation/reporter-account.service';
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
  private readonly account = inject(ReporterAccountService);
  /**
   * La sección de postulaciones no es para cuentas de empresa: no se muestra ni consulta `GET /applications/mine`
   * mientras se carga la cuenta ni para una empresa; si la consulta de la cuenta falla, aparece como para cualquier persona.
   */
  protected readonly showApplications = computed(() => this.account.state() !== 'loading' && !this.account.isEmployer());

  protected readonly quickAccess: readonly QuickAccess[] = [
    { label: 'Publicar oferta', path: '/publish-offer' },
    { label: 'Verificar mi empresa', path: '/company-verification' },
    { label: 'Buscar trabajadores', path: '/workers' },
  ];
}
