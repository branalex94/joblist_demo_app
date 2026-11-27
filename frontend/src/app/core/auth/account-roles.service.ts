import { Injectable, Signal, computed, effect, inject, signal, untracked } from '@angular/core';
import { Subscription } from 'rxjs';
import { AccountApiService } from './account-api.service';
import { SessionService } from './session.service';

/** `loading` mientras se consultan los roles de la sesión, `ready` cuando se conocen (o no hay sesión) y `unavailable` si la consulta falló. */
export type AccountRolesState = 'loading' | 'ready' | 'unavailable';

/**
 * Los roles de la cuenta con sesión, leídos de `GET /me` (el servidor es la fuente de verdad) y no del token, que
 * conserva los de cuando se emitió. Consulta una sola vez por sesión y se reinicia al cerrarla, de modo que una sesión
 * nueva con otra cuenta no hereda los roles anteriores. Solo para decidir qué se ofrece en pantalla: el control de
 * acceso lo hacen los guards y el servidor.
 */
@Injectable({ providedIn: 'root' })
export class AccountRolesService {
  private readonly session = inject(SessionService);
  private readonly account = inject(AccountApiService);
  private readonly rolesSignal = signal<readonly string[]>([]);
  private readonly stateSignal = signal<AccountRolesState>('ready');
  private subscription?: Subscription;

  readonly roles: Signal<readonly string[]> = this.rolesSignal.asReadonly();
  readonly state: Signal<AccountRolesState> = this.stateSignal.asReadonly();

  constructor() {
    // Depende de «hay sesión», no del token: renovar el token no vuelve a consultar la cuenta.
    const authenticated = computed(() => this.session.isAuthenticated() !== null);
    effect(() => {
      const hasSession = authenticated();
      untracked(() => this.sync(hasSession));
    });
  }

  private sync(hasSession: boolean): void {
    // Cancelar la consulta anterior descarta una respuesta tardía de la sesión que ya terminó.
    this.subscription?.unsubscribe();
    this.rolesSignal.set([]);
    if (!hasSession) {
      this.stateSignal.set('ready');
      return;
    }
    this.stateSignal.set('loading');
    this.subscription = this.account.getProfile().subscribe({
      next: (profile) => {
        this.rolesSignal.set(profile.roles);
        this.stateSignal.set('ready');
      },
      error: () => this.stateSignal.set('unavailable'),
    });
  }
}
