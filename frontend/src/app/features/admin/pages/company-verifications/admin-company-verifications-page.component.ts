import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AdminApiService } from '../../../../core/admin/admin-api.service';
import { CompanyVerificationResponse } from '../../../../core/auth/auth-api.service';
import { formatTaxId } from '../../../../core/auth/tax-id';
import { ApiFailure } from '../../../../core/http/api-failure';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';
import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';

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
  readonly requests = signal<CompanyVerificationResponse[]>([]);
  readonly reasons = signal<Record<number, string>>({});
  readonly message = signal('');
  readonly loading = signal(true);
  readonly reviewingId = signal<number | null>(null);
  /** Solicitud a la que se intentó rechazar sin motivo: su campo se marca como inválido con un aviso junto a él. */
  readonly reasonMissingId = signal<number | null>(null);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api.pendingCompanyVerifications().subscribe({
      next: (items) => this.requests.set(items),
      error: () => {
        this.message.set('No fue posible cargar las solicitudes pendientes.');
        this.loading.set(false);
      },
      complete: () => this.loading.set(false),
    });
  }

  reasonOf(id: number): string {
    return this.reasons()[id] ?? '';
  }

  setReason(id: number, value: string): void {
    this.reasons.update((current) => ({ ...current, [id]: value }));
    if (this.reasonMissingId() === id) this.reasonMissingId.set(null);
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
    this.api.reviewCompanyVerification(request.id, approved, reason || undefined).subscribe({
      next: (reviewed) => {
        this.message.set(reviewed.status === 'VERIFIED' ? 'Empresa aprobada.' : 'Solicitud rechazada.');
        this.remove(reviewed.id);
        this.reviewingId.set(null);
      },
      error: (error: unknown) => {
        const code = error instanceof ApiFailure ? error.code : undefined;
        if (code === 'VERIFICATION_REQUEST_NOT_PENDING' || code === 'VERIFICATION_REQUEST_NOT_FOUND') {
          this.message.set('La solicitud ya no está pendiente.');
          this.remove(request.id);
        } else {
          this.message.set('No fue posible guardar la decisión.');
        }
        this.reviewingId.set(null);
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
