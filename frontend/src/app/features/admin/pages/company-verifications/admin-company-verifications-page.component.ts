import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable, catchError, finalize, map, of, throwError } from 'rxjs';
import { AdminApiService } from '../../../../core/admin/admin-api.service';
import { CompanyVerificationResponse } from '../../../../core/auth/auth-api.service';
import { formatTaxId } from '../../../../core/auth/tax-id';
import { ActionDialogService } from '../../../../core/feedback/action-dialog.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';
import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';

/** Lo que la pantalla lista: las solicitudes por revisar o las empresas con la verificación vigente. */
export type VerificationFilter = 'PENDING' | 'VERIFIED';

/** El máximo del motivo que acepta el servidor al revisar o revocar una verificación. */
const MAX_REASON_LENGTH = 500;

/**
 * Lo que entrega una decisión. `stale` trae el texto cuando otra persona ya resolvió la solicitud (o la verificación
 * ya no estaba vigente): la decisión no se puede aplicar, la fila sobra y no hay nada que reintentar.
 */
interface DecisionResult {
  id: number;
  status: string | null;
  stale: string | null;
}

const NOT_PENDING_CODES = ['VERIFICATION_REQUEST_NOT_PENDING', 'VERIFICATION_REQUEST_NOT_FOUND'];
const NOT_REVOCABLE_CODES = ['VERIFICATION_NOT_REVOCABLE', 'VERIFICATION_REQUEST_NOT_FOUND'];

@Component({
  selector: 'app-admin-company-verifications-page',
  standalone: true,
  imports: [DatePipe, LogoutButtonComponent, RouterLink, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './admin-company-verifications-page.component.html',
  styleUrl: './admin-company-verifications-page.component.css',
})
export class AdminCompanyVerificationsPageComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  private readonly dialogs = inject(ActionDialogService);
  readonly formatTaxId = formatTaxId;
  readonly filter = signal<VerificationFilter>('PENDING');
  readonly requests = signal<CompanyVerificationResponse[]>([]);
  readonly loading = signal(true);
  /** El error de carga se queda en la pantalla; el resultado de una decisión lo informa un toast. */
  readonly loadError = signal<string | null>(null);

  ngOnInit(): void {
    this.load();
  }

  setFilter(filter: VerificationFilter): void {
    if (this.filter() === filter || this.loading()) return;
    this.filter.set(filter);
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.loadError.set(null);
    const filter = this.filter();
    const source = filter === 'PENDING' ? this.api.pendingCompanyVerifications() : this.api.companyVerifications('VERIFIED');
    source.pipe(finalize(() => this.loading.set(false))).subscribe({
      next: (items) => this.requests.set(items),
      error: () =>
        this.loadError.set(
          filter === 'PENDING'
            ? 'No fue posible cargar las solicitudes pendientes.'
            : 'No fue posible cargar las empresas verificadas.',
        ),
    });
  }

  /** Aprobar: el motivo es opcional. */
  approve(request: CompanyVerificationResponse): void {
    this.review(request, true);
  }

  /** Rechazar: el motivo es obligatorio. */
  reject(request: CompanyVerificationResponse): void {
    this.review(request, false);
  }

  private review(request: CompanyVerificationResponse, approved: boolean): void {
    const company = request.companyName;
    this.dialogs
      .open<DecisionResult>({
        title: approved ? `Aprobar a ${company}` : `Rechazar la solicitud de ${company}`,
        description: approved
          ? 'La empresa podrá publicar ofertas de empleo.'
          : 'La solicitud se cierra y la empresa podrá enviar una nueva.',
        confirmLabel: approved ? 'Aprobar' : 'Rechazar',
        tone: approved ? 'default' : 'danger',
        reason: {
          label: approved ? 'Motivo' : 'Motivo del rechazo',
          required: !approved,
          maxLength: MAX_REASON_LENGTH,
          missingMessage: 'Escribe el motivo del rechazo.',
        },
        run: ({ reason }) =>
          this.decided(
            request.id,
            this.api.reviewCompanyVerification(request.id, approved, reason || undefined),
            NOT_PENDING_CODES,
            'La solicitud ya no está pendiente.',
          ),
        successMessage: (result) =>
          result.stale ?? (approved ? `Se aprobó a ${company}.` : `Se rechazó la solicitud de ${company}.`),
        returnFocus: () => this.firstButtonOfRow(request.id),
      })
      .subscribe((result) => this.remove(result.id));
  }

  /** Revocar una verificación vigente: el motivo es obligatorio y la consecuencia se dice en el diálogo. */
  revoke(request: CompanyVerificationResponse): void {
    const company = request.companyName;
    this.dialogs
      .open<DecisionResult>({
        title: `Revocar la verificación de ${company}`,
        description:
          'La empresa perderá el rol de empresa y sus ofertas de empleo activas quedarán inactivas. Podrá volver a solicitar la verificación.',
        confirmLabel: 'Revocar',
        tone: 'danger',
        reason: {
          label: 'Motivo de la revocación',
          required: true,
          maxLength: MAX_REASON_LENGTH,
          missingMessage: 'Escribe el motivo de la revocación.',
        },
        run: ({ reason }) =>
          this.decided(
            request.id,
            this.api.revokeCompanyVerification(request.id, reason),
            NOT_REVOCABLE_CODES,
            'La verificación ya no estaba vigente.',
          ),
        successMessage: (result) => result.stale ?? `Se revocó la verificación de ${company}.`,
        returnFocus: () => this.firstButtonOfRow(request.id),
      })
      .subscribe((result) => this.remove(result.id));
  }

  /**
   * Una decisión que el servidor ya no puede aplicar porque otra persona se adelantó no es un error que se reintente:
   * se entrega como un resultado `stale` para que el diálogo se cierre y la fila salga de la lista.
   */
  private decided(
    id: number,
    request: Observable<CompanyVerificationResponse>,
    staleCodes: readonly string[],
    staleText: string,
  ): Observable<DecisionResult> {
    return request.pipe(
      map((done) => ({ id: done.id, status: done.status, stale: null })),
      catchError((error: unknown) =>
        error instanceof ApiFailure && staleCodes.includes(error.code ?? '')
          ? of({ id, status: null, stale: staleText })
          : throwError(() => error),
      ),
    );
  }

  private remove(id: number): void {
    this.requests.update((items) => items.filter((item) => item.id !== id));
  }

  /** La decisión quita la tarjeta: el foco va al primer botón de la fila o, si no queda ninguna, al encabezado. */
  private firstButtonOfRow(id: number): HTMLElement | null {
    return document.querySelector<HTMLElement>(`article[data-request-id="${id}"] button`);
  }
}
