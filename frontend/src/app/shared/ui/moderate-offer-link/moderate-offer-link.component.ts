import { Component, Input, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AccountApiService } from '../../../core/auth/account-api.service';
import { hasAdministrativeRole } from '../../../core/auth/roles';
import { SessionService } from '../../../core/auth/session.service';

/**
 * Enlace «Moderar» del detalle de una oferta: abre esa oferta en la pantalla de moderación. Solo lo ve una persona
 * con sesión cuyos roles (leídos de `GET /me`) incluyen ADMIN o MODERATOR. Ocultarlo es solo comodidad: el control de
 * acceso lo hacen el servidor y `adminGuard`. El detalle público solo muestra ofertas activas, por eso el enlace
 * abre el filtro «Activas».
 */
@Component({
  selector: 'app-moderate-offer-link',
  standalone: true,
  imports: [RouterLink],
  template: `@if (visible()) {
    <a class="moderate-link" routerLink="/admin/offers" [queryParams]="{ status: 'ACTIVE', offerId: offerId }">Moderar</a>
  }`,
  styles: [`
    .moderate-link { display: inline-block; margin-top: 8px; color: var(--color-primary-dark); font-weight: 700; text-decoration: none; }
    .moderate-link:hover { text-decoration: underline; }
  `],
})
export class ModerateOfferLinkComponent implements OnInit {
  private readonly session = inject(SessionService);
  private readonly account = inject(AccountApiService);
  protected readonly visible = signal(false);

  @Input({ required: true }) offerId!: number;

  ngOnInit(): void {
    if (!this.session.isAuthenticated()) {
      return;
    }
    this.account.getProfile().subscribe({
      next: (profile) => this.visible.set(hasAdministrativeRole(profile.roles)),
      error: () => this.visible.set(false),
    });
  }
}
