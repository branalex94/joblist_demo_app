import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { AdminApiService, AdminAccount } from '../../../../core/admin/admin-api.service';
import { ActionDialogService } from '../../../../core/feedback/action-dialog.service';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

/** El máximo del motivo que acepta el servidor en las acciones de moderación sobre cuentas. */
const MAX_REASON_LENGTH = 1000;

@Component({
  selector: 'app-admin-users-page',
  standalone: true,
  imports: [LogoutButtonComponent, RouterLink, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './admin-users-page.component.html',
  styleUrl: './admin-users-page.component.css',
})
export class AdminUsersPageComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  private readonly dialogs = inject(ActionDialogService);
  readonly accounts = signal<AdminAccount[]>([]);
  readonly loading = signal(true);
  /** El error de carga del listado se queda en la pantalla; el resultado de una acción lo informa un toast. */
  readonly loadError = signal<string | null>(null);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.loadError.set(null);
    this.api.accounts().pipe(finalize(() => this.loading.set(false))).subscribe({
      next: (items) => this.accounts.set(items),
      error: () => this.loadError.set('No fue posible cargar las cuentas.'),
    });
  }

  /** Advertir registra la acción y no cambia la cuenta: se suma una advertencia a su conteo sin pedir la lista. */
  warn(account: AdminAccount): void {
    this.dialogs
      .open({
        title: `Advertir a ${account.fullName}`,
        description: 'La persona recibirá un aviso con este motivo.',
        confirmLabel: 'Advertir',
        reason: {
          label: 'Motivo de la advertencia',
          required: true,
          maxLength: MAX_REASON_LENGTH,
          missingMessage: 'Escribe el motivo de la advertencia.',
        },
        run: ({ reason }) => this.api.warnAccount(account.id, reason),
        successMessage: () => `Se advirtió a ${account.fullName}.`,
        returnFocus: () => this.firstButtonOfRow(account.id),
      })
      .subscribe(() =>
        this.accounts.update((items) =>
          items.map((item) => (item.id === account.id ? { ...item, warningCount: item.warningCount + 1 } : item)),
        ),
      );
  }

  suspend(account: AdminAccount): void {
    this.dialogs
      .open({
        title: `Suspender a ${account.fullName}`,
        description: 'La cuenta perderá el acceso y se cerrarán sus sesiones.',
        confirmLabel: 'Suspender',
        tone: 'danger',
        reason: {
          label: 'Motivo de la suspensión',
          required: true,
          maxLength: MAX_REASON_LENGTH,
          missingMessage: 'Escribe el motivo de la suspensión.',
        },
        run: ({ reason }) => this.api.suspendAccount(account.id, reason),
        successMessage: () => `Se suspendió a ${account.fullName}.`,
        returnFocus: () => this.firstButtonOfRow(account.id),
      })
      .subscribe((updated) => this.replace(updated));
  }

  restore(account: AdminAccount): void {
    this.dialogs
      .open({
        title: `Restaurar a ${account.fullName}`,
        description: 'La cuenta recuperará el acceso.',
        confirmLabel: 'Restaurar',
        reason: {
          label: 'Motivo de la restauración',
          required: true,
          maxLength: MAX_REASON_LENGTH,
          missingMessage: 'Escribe el motivo de la restauración.',
        },
        run: ({ reason }) => this.api.restoreAccount(account.id, reason),
        successMessage: () => `Se restauró a ${account.fullName}.`,
        returnFocus: () => this.firstButtonOfRow(account.id),
      })
      .subscribe((updated) => this.replace(updated));
  }

  /** La respuesta trae la cuenta ya actualizada: reemplaza a la de la lista sin volver a pedirla. */
  private replace(updated: AdminAccount): void {
    this.accounts.update((items) => items.map((item) => (item.id === updated.id ? updated : item)));
  }

  /**
   * Suspender o restaurar cambia los botones de la fila, así que el control que abrió el diálogo ya no existe al
   * cerrarlo: el foco va al primer botón de la fila de esa cuenta.
   */
  private firstButtonOfRow(accountId: number): HTMLElement | null {
    return document.querySelector<HTMLElement>(`article[data-account-id="${accountId}"] button`);
  }
}
