import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { finalize } from 'rxjs';
import { RouterLink } from '@angular/router';
import {
  AdminApiService,
  AdminReport,
  ReportAction,
  ReportContact,
} from '../../../../core/admin/admin-api.service';
import {
  OFFER_STATUS_LABELS,
  isModerationFilterStatus,
  moderationActionsFor,
} from '../../../../core/admin/offer-moderation';
import { ApiFailure } from '../../../../core/http/api-failure';
import { reportCategoryLabel, reportTargetLabel } from '../../../../core/moderation/report-labels';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

/** Lo que se elige en una fila: nada (solo resolver) o la acción sobre el objetivo. */
export type RowAction = '' | ReportAction;

export interface ReportActionOption {
  action: ReportAction;
  label: string;
}

const OFFER_ACTION_LABELS: Readonly<Record<'HIDE' | 'CLOSE' | 'REJECT', string>> = {
  HIDE: 'Ocultar la oferta',
  CLOSE: 'Cerrar la oferta',
  REJECT: 'Rechazar la oferta',
};

const ACCOUNT_STATUS_LABELS: Readonly<Record<string, string>> = {
  PENDING_VERIFICATION: 'Sin verificar',
  ACTIVE: 'Activa',
  SUSPENDED: 'Suspendida',
};

@Component({
  selector: 'app-admin-reports-page',
  standalone: true,
  imports: [LogoutButtonComponent, RouterLink, DatePipe, LoadingStateComponent],
  templateUrl: './admin-reports-page.component.html',
  styleUrl: './admin-reports-page.component.css',
})
export class AdminReportsPageComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  readonly reports = signal<AdminReport[]>([]);
  readonly message = signal('');
  readonly reason = signal('');
  readonly reasonError = signal('');
  readonly loading = signal(true);
  readonly resolvingReportId = signal<number | null>(null);
  readonly contactingReportId = signal<number | null>(null);
  readonly selectedActions = signal<Record<number, RowAction>>({});
  readonly suspensionEnds = signal<Record<number, string>>({});
  readonly rowErrors = signal<Record<number, string>>({});
  readonly contacts = signal<Record<number, ReportContact>>({});
  readonly busy = computed(
    () => this.loading() || this.resolvingReportId() !== null || this.contactingReportId() !== null,
  );
  readonly categoryLabel = reportCategoryLabel;
  readonly targetLabel = reportTargetLabel;
  readonly offerStatusLabels = OFFER_STATUS_LABELS;

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api
      .reports()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (items) => this.reports.set(items),
        error: () => this.message.set('No fue posible cargar los reportes.'),
      });
  }

  /** Las acciones sobre el objetivo que el estado actual admite: las de la oferta que el panel de moderación ofrece, o suspender la cuenta. */
  actionsFor(report: AdminReport): readonly ReportActionOption[] {
    if (report.targetType === 'USER') {
      return [{ action: 'SUSPEND', label: 'Suspender la cuenta' }];
    }
    const status = report.target?.offerStatus;
    if (!status) {
      return [];
    }
    return moderationActionsFor(status)
      .filter((option) => option.action === 'HIDE' || option.action === 'CLOSE' || option.action === 'REJECT')
      .map((option) => ({
        action: option.action as 'HIDE' | 'CLOSE' | 'REJECT',
        label: OFFER_ACTION_LABELS[option.action as 'HIDE' | 'CLOSE' | 'REJECT'],
      }));
  }

  /** El enlace al panel de moderación de ofertas con esa oferta; no existe para los estados que el panel no filtra. */
  moderationQuery(report: AdminReport): { offerId: number; status: string } | null {
    const status = report.target?.offerStatus;
    if (report.targetType !== 'OFFER' || !status || !isModerationFilterStatus(status)) {
      return null;
    }
    return { offerId: report.targetId, status };
  }

  contactLabel(report: AdminReport): string {
    return report.targetType === 'OFFER' ? 'Contactar al autor' : 'Contactar a la cuenta';
  }

  accountStatusLabel(status: string): string {
    return ACCOUNT_STATUS_LABELS[status] ?? status;
  }

  selectedAction(report: AdminReport): RowAction {
    return this.selectedActions()[report.id] ?? '';
  }

  selectAction(report: AdminReport, value: string): void {
    const allowed = this.actionsFor(report).some((option) => option.action === value);
    this.selectedActions.update((current) => ({ ...current, [report.id]: allowed ? (value as ReportAction) : '' }));
  }

  setSuspensionEnd(report: AdminReport, value: string): void {
    this.suspensionEnds.update((current) => ({ ...current, [report.id]: value }));
  }

  openContact(report: AdminReport): void {
    this.contactingReportId.set(report.id);
    this.setRowError(report.id, '');
    this.api
      .reportContact(report.id)
      .pipe(finalize(() => this.contactingReportId.set(null)))
      .subscribe({
        next: (contact) => {
          this.contacts.update((current) => ({ ...current, [report.id]: contact }));
          window.open(contact.whatsappUrl, '_blank', 'noopener,noreferrer');
        },
        error: (failure: unknown) =>
          this.setRowError(
            report.id,
            failure instanceof ApiFailure ? failure.message : 'No fue posible abrir el contacto.',
          ),
      });
  }

  resolve(report: AdminReport, decision: 'RESOLVE' | 'DISMISS'): void {
    const reason = this.reason().trim();
    if (!reason) {
      this.reasonError.set('Escribe el motivo de resolución.');
      return;
    }

    const action = decision === 'RESOLVE' ? this.selectedAction(report) : '';
    this.reasonError.set('');
    this.setRowError(report.id, '');
    this.resolvingReportId.set(report.id);
    this.message.set('');
    this.api
      .resolveReport(
        report.id,
        decision,
        reason,
        action || undefined,
        action === 'SUSPEND' ? this.suspensionEndOf(report) : undefined,
      )
      .pipe(finalize(() => this.resolvingReportId.set(null)))
      .subscribe({
        next: (resolved) => {
          this.message.set('Reporte actualizado.');
          this.reason.set('');
          this.reports.update((items) => items.filter((item) => item.id !== resolved.id));
        },
        error: (failure: unknown) =>
          this.setRowError(
            report.id,
            failure instanceof ApiFailure ? failure.message : 'No fue posible actualizar el reporte.',
          ),
      });
  }

  private suspensionEndOf(report: AdminReport): string | null {
    const value = this.suspensionEnds()[report.id];
    return value ? new Date(value).toISOString() : null;
  }

  private setRowError(reportId: number, text: string): void {
    this.rowErrors.update((current) => ({ ...current, [reportId]: text }));
  }
}
