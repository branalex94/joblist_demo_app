import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable, finalize } from 'rxjs';
import { AdminApiService, AdminAccount } from '../../../../core/admin/admin-api.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

/** El error de una acción, con la cuenta sobre la que se intentó para mostrarlo junto a sus botones. */
interface ActionError {
  accountId: number;
  message: string;
}

@Component({
  selector: 'app-admin-users-page',
  standalone: true,
  imports: [LogoutButtonComponent, RouterLink, LoadingStateComponent],
  templateUrl: './admin-users-page.component.html',
  styleUrl: './admin-users-page.component.css',
})
export class AdminUsersPageComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  readonly accounts = signal<AdminAccount[]>([]);
  readonly message = signal('');
  readonly reason = signal('');
  /** El error del motivo, bajo el campo. */
  readonly reasonError = signal('');
  /** El error de la última acción, junto a los botones de la cuenta afectada. */
  readonly actionError = signal<ActionError | null>(null);
  readonly loading = signal(true);
  readonly updatingAccountId = signal<number | null>(null);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api.accounts().pipe(finalize(() => this.loading.set(false))).subscribe({
      next: (items) => this.accounts.set(items),
      error: () => this.message.set('No fue posible cargar las cuentas.'),
    });
  }

  setReason(value: string): void {
    this.reason.set(value);
    if (value.trim()) this.reasonError.set('');
  }

  /** Suspende o restaura la cuenta; la respuesta trae la cuenta ya actualizada. */
  action(account: AdminAccount, suspend: boolean): void {
    this.perform(account, 'Escribe el motivo de la acción.', (reason) =>
      suspend ? this.api.suspendAccount(account.id, reason) : this.api.restoreAccount(account.id, reason),
      'Cuenta actualizada.', 'No fue posible actualizar la cuenta.', (updated) =>
        this.accounts.update((items) => items.map((item) => item.id === updated.id ? updated : item)));
  }

  /**
   * Advierte a la cuenta. La respuesta es la acción registrada y no la cuenta: se suma una advertencia a su conteo sin
   * volver a pedir la lista; el servidor sigue siendo la fuente y el conteo se corrige al recargar.
   */
  warn(account: AdminAccount): void {
    this.perform(account, 'Escribe el motivo de la advertencia.', (reason) => this.api.warnAccount(account.id, reason),
      'Advertencia registrada.', 'No fue posible registrar la advertencia.', () =>
        this.accounts.update((items) => items.map((item) =>
          item.id === account.id ? { ...item, warningCount: item.warningCount + 1 } : item)));
  }

  private perform<T>(account: AdminAccount, missingReason: string, request: (reason: string) => Observable<T>,
      success: string, failure: string, apply: (result: T) => void): void {
    const reason = this.reason().trim();
    if (!reason) {
      this.reasonError.set(missingReason);
      return;
    }
    if (this.updatingAccountId() !== null) return;

    this.reasonError.set('');
    this.actionError.set(null);
    this.message.set('');
    this.updatingAccountId.set(account.id);
    request(reason).pipe(finalize(() => this.updatingAccountId.set(null))).subscribe({
      next: (result) => {
        apply(result);
        this.message.set(success);
        this.reason.set('');
      },
      error: (error: unknown) =>
        this.actionError.set({ accountId: account.id, message: error instanceof ApiFailure ? error.message : failure }),
    });
  }
}
