import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AccountApiService } from '../../../core/auth/account-api.service';
import { hasAdministrativeRole } from '../../../core/auth/roles';
import { SessionService } from '../../../core/auth/session.service';

/**
 * Punto de entrada a la sección administrativa: muestra «Moderación» solo a una persona con sesión cuyos roles
 * (leídos de `GET /me`) incluyen ADMIN o MODERATOR. Ocultarlo es solo comodidad: el control de acceso lo hacen
 * el servidor y `adminGuard`.
 */
@Component({
  selector: 'app-admin-link',
  standalone: true,
  imports: [RouterLink],
  template: `@if (visible()) { <a routerLink="/admin/offers">Moderación</a> }`,
})
export class AdminLinkComponent implements OnInit {
  private readonly session = inject(SessionService);
  private readonly account = inject(AccountApiService);
  protected readonly visible = signal(false);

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
