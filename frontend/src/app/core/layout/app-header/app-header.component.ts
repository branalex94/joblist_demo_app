import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AccountRolesService } from '../../auth/account-roles.service';
import { SessionService } from '../../auth/session.service';
import { UnreadNoticesService } from '../../moderation/unread-notices.service';
import { LogoutButtonComponent } from '../../../shared/ui/logout-button/logout-button.component';
import { COMMON_MEMBER_LINKS, NAV_PROFILES, NavLink, resolveNavProfile } from './nav-profiles';

/** Cabecera de navegación global: la marca, los enlaces del perfil de la persona y «Cerrar sesión» si hay sesión. */
@Component({
  selector: 'app-header',
  standalone: true,
  imports: [RouterLink, LogoutButtonComponent],
  templateUrl: './app-header.component.html',
  styleUrl: './app-header.component.css',
})
export class AppHeaderComponent {
  protected readonly session = inject(SessionService);
  private readonly accountRoles = inject(AccountRolesService);
  protected readonly unreadNotices = inject(UnreadNoticesService).count;
  protected readonly unreadText = unreadNoticesText;

  /**
   * Los enlaces del perfil de la persona. Sin sesión, los del visitante; con sesión, los comunes mientras llegan los
   * roles (la cabecera no queda vacía ni muestra enlaces que luego tendría que quitar), los de una persona común si
   * la cuenta no se pudo leer (sin mostrar un error) y los del perfil que resuelven los roles cuando se conocen.
   */
  protected readonly links = computed<readonly NavLink[]>(() => {
    if (this.session.isAuthenticated() === null) return NAV_PROFILES.guest;
    switch (this.accountRoles.state()) {
      case 'loading':
        return COMMON_MEMBER_LINKS;
      case 'unavailable':
        return NAV_PROFILES.member;
      default:
        return NAV_PROFILES[resolveNavProfile(true, this.accountRoles.roles())];
    }
  });
}

/** Texto accesible del indicador: «1 aviso sin leer», «3 avisos sin leer». */
export function unreadNoticesText(count: number): string {
  return count === 1 ? '1 aviso sin leer' : `${count} avisos sin leer`;
}
