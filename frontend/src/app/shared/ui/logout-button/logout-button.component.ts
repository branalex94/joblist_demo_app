import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { SessionService } from '../../../core/auth/session.service';
import { DEFAULT_DESTINATION } from '../../../core/navigation/default-destination';
import { ButtonComponent } from '../button/button.component';

/** Cierra la sesión (el servicio tolera que falle la revocación) y lleva a la pantalla por defecto. */
@Component({
  selector: 'app-logout-button',
  standalone: true,
  imports: [ButtonComponent],
  template: `@if (session.isAuthenticated()) {
    <app-button variant="secondary" size="sm" [disabled]="busy()" (click)="logout()">Cerrar sesión</app-button>
  }`,
})
export class LogoutButtonComponent {
  protected readonly session = inject(SessionService);
  private readonly router = inject(Router);
  protected readonly busy = signal(false);

  logout(): void {
    if (this.busy()) {
      return;
    }
    this.busy.set(true);
    this.session.logout().subscribe({
      complete: () => {
        this.busy.set(false);
        void this.router.navigateByUrl(DEFAULT_DESTINATION);
      },
    });
  }
}
