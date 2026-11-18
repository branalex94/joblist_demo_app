import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AdminApiService, AdminAccount } from '../../../../core/admin/admin-api.service';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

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
  readonly loading = signal(true);
  readonly updatingAccountId = signal<number | null>(null);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api.accounts().subscribe({
      next: (items) => this.accounts.set(items),
      error: () => {
        this.message.set('No fue posible cargar las cuentas.');
        this.loading.set(false);
      },
      complete: () => this.loading.set(false),
    });
  }

  action(account: AdminAccount, suspend: boolean): void {
    const reason = this.reason().trim();
    if (!reason) {
      this.message.set('Escribe un motivo para la acción.');
      return;
    }

    this.updatingAccountId.set(account.id);
    this.message.set('');
    const request = suspend
      ? this.api.suspendAccount(account.id, reason)
      : this.api.restoreAccount(account.id, reason);
    request.subscribe({
      next: (updated) => {
        this.message.set('Cuenta actualizada.');
        this.reason.set('');
        this.accounts.update((items) => items.map((item) => item.id === updated.id ? updated : item));
      },
      error: () => {
        this.message.set('No fue posible actualizar la cuenta.');
        this.updatingAccountId.set(null);
      },
      complete: () => this.updatingAccountId.set(null),
    });
  }
}
