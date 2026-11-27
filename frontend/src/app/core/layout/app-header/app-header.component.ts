import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { SessionService } from '../../auth/session.service';
import { ReporterAccountService } from '../../moderation/reporter-account.service';
import { UnreadNoticesService } from '../../moderation/unread-notices.service';
import { AdminLinkComponent } from '../../../shared/ui/admin-link/admin-link.component';
import { LogoutButtonComponent } from '../../../shared/ui/logout-button/logout-button.component';

interface NavLink { label: string; path: string; /** Muestra el indicador de avisos sin leer. */ unread?: boolean; /** No es para cuentas de empresa: se oculta mientras no se sepa que la cuenta no lo es. */ notEmployer?: boolean; }

/** Enlaces que ve cualquier persona. */
const PUBLIC_LINKS: readonly NavLink[] = [{ label: 'Oportunidades', path: '/offers' }];
/** Enlaces de quien no tiene sesión. */
const GUEST_LINKS: readonly NavLink[] = [
  { label: 'Iniciar sesión', path: '/login' },
  { label: 'Crear cuenta', path: '/register' },
];
/** Enlaces de quien tiene sesión; «Moderación» y «Cerrar sesión» los aportan sus propios componentes. */
const MEMBER_LINKS: readonly NavLink[] = [
  { label: 'Publicar oferta', path: '/publish-offer' },
  { label: 'Mis ofertas', path: '/my-offers' },
  { label: 'Mis postulaciones', path: '/my-applications', notEmployer: true },
  { label: 'Mi perfil laboral', path: '/job-profile' },
  { label: 'Buscar trabajadores', path: '/workers' },
  { label: 'Avisos', path: '/notices', unread: true },
  { label: 'Mi cuenta', path: '/account' },
];

/** Cabecera de navegación global: la marca, los enlaces según la sesión, «Moderación» según el rol y «Cerrar sesión». */
@Component({
  selector: 'app-header',
  standalone: true,
  imports: [RouterLink, AdminLinkComponent, LogoutButtonComponent],
  templateUrl: './app-header.component.html',
  styleUrl: './app-header.component.css',
})
export class AppHeaderComponent {
  protected readonly session = inject(SessionService);
  protected readonly unreadNotices = inject(UnreadNoticesService).count;
  protected readonly publicLinks = PUBLIC_LINKS;
  protected readonly guestLinks = GUEST_LINKS;
  protected readonly memberLinks = MEMBER_LINKS;
  private readonly account = inject(ReporterAccountService);
  /**
   * Los enlaces que no son para empresas se muestran cuando se sabe que la cuenta no es de empresa; si la consulta de
   * la cuenta falla se muestran, como a cualquier persona. Es solo navegación: el servidor decide.
   */
  protected readonly showNotEmployerLinks = computed(() => this.account.state() !== 'loading' && !this.account.isEmployer());
  protected readonly unreadText = unreadNoticesText;
}

/** Texto accesible del indicador: «1 aviso sin leer», «3 avisos sin leer». */
export function unreadNoticesText(count: number): string {
  return count === 1 ? '1 aviso sin leer' : `${count} avisos sin leer`;
}
