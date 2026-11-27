import { Injectable, Signal, computed, effect, inject, signal, untracked } from '@angular/core';
import { Subscription } from 'rxjs';
import { AccountApiService } from '../auth/account-api.service';
import { SessionService } from '../auth/session.service';

/**
 * Lo que la interfaz sabe de quien quiere reportar: `guest` sin sesión, `loading` mientras se consulta la cuenta,
 * `unverified` si no está activa y verificada, `verified` si puede reportar y `unavailable` si la consulta falló.
 */
export type ReporterState = 'loading' | 'guest' | 'unverified' | 'verified' | 'unavailable';

/**
 * Estado de la cuenta para las acciones de reportar. Consulta `GET /me` una sola vez por sesión, por muchas
 * acciones que tenga una pantalla, y la vuelve a consultar al iniciar sesión de nuevo. Ocultar una acción con este
 * estado es solo comodidad: el servidor decide (`VERIFIED_ACCOUNT_REQUIRED`, `CANNOT_REPORT_OWN_ACCOUNT`).
 */
@Injectable({ providedIn: 'root' })
export class ReporterAccountService {
  private readonly session = inject(SessionService);
  private readonly account = inject(AccountApiService);
  private readonly stateSignal = signal<ReporterState>('loading');
  private readonly accountIdSignal = signal<number | null>(null);
  private readonly employerSignal = signal(false);
  private subscription?: Subscription;

  readonly state: Signal<ReporterState> = this.stateSignal.asReadonly();
  readonly accountId: Signal<number | null> = this.accountIdSignal.asReadonly();
  /**
   * `true` solo cuando se sabe que la cuenta tiene el rol `EMPLOYER` (rol de `GET /me`): falso sin sesión, mientras
   * carga y si la consulta falla. El servidor decide (`EMPLOYER_CANNOT_APPLY`); esto solo evita ofrecer la acción.
   */
  readonly isEmployer: Signal<boolean> = this.employerSignal.asReadonly();

  constructor() {
    // Depende de «hay sesión», no del token: renovar el token no vuelve a consultar la cuenta.
    const authenticated = computed(() => this.session.isAuthenticated() !== null);
    effect(() => {
      const hasSession = authenticated();
      untracked(() => this.sync(hasSession));
    });
  }

  private sync(hasSession: boolean): void {
    this.subscription?.unsubscribe();
    this.accountIdSignal.set(null);
    this.employerSignal.set(false);
    if (!hasSession) {
      this.stateSignal.set('guest');
      return;
    }
    this.stateSignal.set('loading');
    this.subscription = this.account.getProfile().subscribe({
      next: (profile) => {
        this.accountIdSignal.set(profile.id);
        this.employerSignal.set(profile.roles.includes('EMPLOYER'));
        this.stateSignal.set(profile.phoneVerified && profile.status === 'ACTIVE' ? 'verified' : 'unverified');
      },
      error: () => this.stateSignal.set('unavailable'),
    });
  }
}
