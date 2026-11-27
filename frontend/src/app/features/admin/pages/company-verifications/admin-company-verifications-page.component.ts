import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { AdminApiService } from '../../../../core/admin/admin-api.service';
import { CompanyVerificationResponse } from '../../../../core/auth/auth-api.service';
import { formatTaxId } from '../../../../core/auth/tax-id';
import { ApiFailure } from '../../../../core/http/api-failure';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';
import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';

/** Lo que la pantalla lista: las solicitudes por revisar o las empresas con la verificación vigente. */
export type VerificationFilter = 'PENDING' | 'VERIFIED';

@Component({
  selector: 'app-admin-company-verifications-page',
  standalone: true,
  imports: [DatePipe, LogoutButtonComponent, RouterLink, LoadingStateComponent],
  templateUrl: './admin-company-verifications-page.component.html',
  styleUrl: './admin-company-verifications-page.component.css',
})
export class AdminCompanyVerificationsPageComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  readonly formatTaxId = formatTaxId;
  readonly filter = signal<VerificationFilter>('PENDING');
  readonly requests = signal<CompanyVerificationResponse[]>([]);
  readonly reasons = signal<Record<number, string>>({});
  readonly message = signal('');
  readonly loading = signal(true);
  readonly reviewingId = signal<number | null>(null);
  /** Empresa cuya revocación está a la espera de confirmación. */
  readonly confirmingId = signal<number | null>(null);
  readonly revokingId = signal<number | null>(null);
  /** Error de la última revocación, mostrado junto a la acción de esa empresa. */
  readonly revokeError = signal<{ id: number; text: string } | null>(null);
  /** Solicitud a la que se intentó decidir sin motivo: su campo se marca como inválido con un aviso junto a él. */
  readonly reasonMissingId = signal<number | null>(null);

  ngOnInit(): void {
    this.load();
  }

  setFilter(filter: VerificationFilter): void {
    if (this.filter() === filter || this.loading()) return;
    this.filter.set(filter);
    this.message.set('');
    this.confirmingId.set(null);
    this.reasonMissingId.set(null);
    this.revokeError.set(null);
    this.reasons.set({});
    this.load();
  }

  load(): void {
    this.loading.set(true);
    const filter = this.filter();
    const source = filter === 'PENDING' ? this.api.pendingCompanyVerifications() : this.api.companyVerifications('VERIFIED');
    source.pipe(finalize(() => this.loading.set(false))).subscribe({
      next: (items) => this.requests.set(items),
      error: () =>
        this.message.set(
          filter === 'PENDING'
            ? 'No fue posible cargar las solicitudes pendientes.'
            : 'No fue posible cargar las empresas verificadas.',
        ),
    });
  }

  reasonOf(id: number): string {
    return this.reasons()[id] ?? '';
  }

  setReason(id: number, value: string): void {
    this.reasons.update((current) => ({ ...current, [id]: value }));
    if (this.reasonMissingId() === id) this.reasonMissingId.set(null);
    if (this.revokeError()?.id === id) this.revokeError.set(null);
  }

  review(request: CompanyVerificationResponse, approved: boolean): void {
    if (this.reviewingId() !== null) return;
    const reason = this.reasonOf(request.id).trim();
    if (!approved && !reason) {
      this.message.set('');
      this.reasonMissingId.set(request.id);
      document.getElementById('reason-' + request.id)?.focus();
      return;
    }

    this.reasonMissingId.set(null);
    this.reviewingId.set(request.id);
    this.message.set('');
    this.api
      .reviewCompanyVerification(request.id, approved, reason || undefined)
      .pipe(finalize(() => this.reviewingId.set(null)))
      .subscribe({
        next: (reviewed) => {
          this.message.set(reviewed.status === 'VERIFIED' ? 'Empresa aprobada.' : 'Solicitud rechazada.');
          this.remove(reviewed.id);
        },
        error: (error: unknown) => {
          const code = error instanceof ApiFailure ? error.code : undefined;
          if (code === 'VERIFICATION_REQUEST_NOT_PENDING' || code === 'VERIFICATION_REQUEST_NOT_FOUND') {
            this.message.set('La solicitud ya no está pendiente.');
            this.remove(request.id);
          } else {
            this.message.set('No fue posible guardar la decisión.');
          }
        },
      });
  }

  /** Primer paso de la revocación: exige el motivo y pide confirmar antes de enviar nada. */
  askToRevoke(request: CompanyVerificationResponse): void {
    if (this.revokingId() !== null) return;
    this.revokeError.set(null);
    if (!this.reasonOf(request.id).trim()) {
      this.message.set('');
      this.confirmingId.set(null);
      this.reasonMissingId.set(request.id);
      document.getElementById('reason-' + request.id)?.focus();
      return;
    }
    this.reasonMissingId.set(null);
    this.confirmingId.set(request.id);
  }

  cancelRevoke(): void {
    if (this.revokingId() === null) this.confirmingId.set(null);
  }

  confirmRevoke(request: CompanyVerificationResponse): void {
    if (this.revokingId() !== null) return;
    const reason = this.reasonOf(request.id).trim();
    if (!reason) {
      this.askToRevoke(request);
      return;
    }
    this.message.set('');
    this.revokeError.set(null);
    this.revokingId.set(request.id);
    this.api
      .revokeCompanyVerification(request.id, reason)
      .pipe(finalize(() => { this.revokingId.set(null); this.confirmingId.set(null); }))
      .subscribe({
        next: (revoked) => {
          this.message.set('Verificación revocada.');
          this.remove(revoked.id);
        },
        error: (error: unknown) => {
          const code = error instanceof ApiFailure ? error.code : undefined;
          if (code === 'VERIFICATION_NOT_REVOCABLE' || code === 'VERIFICATION_REQUEST_NOT_FOUND') {
            this.message.set('La verificación ya no estaba vigente.');
            this.remove(request.id);
          } else {
            this.revokeError.set({
              id: request.id,
              text: error instanceof ApiFailure ? error.message : 'No fue posible revocar la verificación.',
            });
          }
        },
      });
  }

  private remove(id: number): void {
    this.requests.update((items) => items.filter((item) => item.id !== id));
    this.reasons.update((current) => {
      const { [id]: _removed, ...rest } = current;
      return rest;
    });
  }
}
