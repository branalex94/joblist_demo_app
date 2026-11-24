import { Injectable, Signal, computed, effect, inject, signal, untracked } from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';
import { Subscription, filter } from 'rxjs';
import { SessionService } from '../auth/session.service';
import { NoticesApiService } from './notices-api.service';

/** Pantallas a las que, al entrar, se vuelve a consultar cuántos avisos hay sin leer. */
const REFRESH_PATHS: readonly string[] = ['/', '/notices'];

/**
 * Cuántos avisos de moderación tiene la persona sin leer, para el indicador de la cabecera. Se consulta al haber
 * sesión y al entrar a `/` o `/notices`, y se ajusta sin pedirlo de nuevo cuando la persona marca avisos. Si la
 * consulta falla el conteo queda en cero: es solo una señal y no debe mostrar errores en la navegación.
 */
@Injectable({ providedIn: 'root' })
export class UnreadNoticesService {
  private readonly session = inject(SessionService);
  private readonly api = inject(NoticesApiService);
  private readonly countSignal = signal(0);
  private readonly hasSession = computed(() => this.session.isAuthenticated() !== null);
  private subscription?: Subscription;

  readonly count: Signal<number> = this.countSignal.asReadonly();

  constructor() {
    // Depende de «hay sesión», no del token: renovar el token no vuelve a consultar.
    effect(() => {
      const authenticated = this.hasSession();
      untracked(() => (authenticated ? this.refresh() : this.reset()));
    });
    inject(Router).events.pipe(filter((event) => event instanceof NavigationEnd)).subscribe((event) => {
      const path = event.urlAfterRedirects.split(/[?#]/)[0];
      if (this.hasSession() && REFRESH_PATHS.includes(path)) {
        this.refresh();
      }
    });
  }

  /** Vuelve a pedir el conteo al servidor; una respuesta anterior que aún no llegó se descarta. */
  refresh(): void {
    this.subscription?.unsubscribe();
    this.subscription = this.api.unreadCount().subscribe({
      next: (unread) => this.countSignal.set(unread.count),
      error: () => this.countSignal.set(0),
    });
  }

  /** La persona marcó un aviso como leído. */
  markedOne(): void {
    this.countSignal.update((count) => Math.max(0, count - 1));
  }

  /** La persona marcó todos los avisos como leídos. */
  markedAll(): void {
    this.countSignal.set(0);
  }

  private reset(): void {
    this.subscription?.unsubscribe();
    this.countSignal.set(0);
  }
}
