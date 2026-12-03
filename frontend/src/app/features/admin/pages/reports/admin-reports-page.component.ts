import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';
import { Component, OnInit, TemplateRef, ViewChild, computed, inject, signal } from '@angular/core';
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
import { ActionDialogBodyContext } from '../../../../core/feedback/action-dialog.model';
import { ActionDialogService } from '../../../../core/feedback/action-dialog.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { reportCategoryLabel, reportTargetLabel } from '../../../../core/moderation/report-labels';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

/** El máximo del motivo que acepta el servidor al resolver o descartar un reporte. */
const MAX_REASON_LENGTH = 1000;

/** Lo que se elige en el diálogo de resolver: nada (solo resolver) o la acción sobre el objetivo. */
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
  imports: [LogoutButtonComponent, RouterLink, DatePipe, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './admin-reports-page.component.html',
  styleUrl: './admin-reports-page.component.css',
})
export class AdminReportsPageComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  private readonly dialogs = inject(ActionDialogService);
  /** Los campos propios de «Resolver», declarados en la plantilla para enlazarlos a las señales de esta pantalla. */
  @ViewChild('resolveFields', { static: true }) private resolveFields!: TemplateRef<ActionDialogBodyContext>;
  readonly reports = signal<AdminReport[]>([]);
  readonly loading = signal(true);
  /** El error de carga se queda en la pantalla; el resultado de resolver o descartar lo informa un toast. */
  readonly loadError = signal<string | null>(null);
  readonly contactingReportId = signal<number | null>(null);
  /** El reporte que se está resolviendo en el diálogo: de él salen las acciones que ofrece el selector. */
  readonly resolving = signal<AdminReport | null>(null);
  readonly resolveAction = signal<RowAction>('');
  readonly suspensionEnd = signal('');
  readonly contactErrors = signal<Record<number, string>>({});
  readonly contacts = signal<Record<number, ReportContact>>({});
  readonly busy = computed(() => this.loading() || this.contactingReportId() !== null);
  /** «Suspender la cuenta» con una fecha de fin que ya pasó no se puede confirmar: el servidor la rechazaría. */
  readonly canResolve = computed(() => {
    const end = this.suspensionEnd();
    if (this.resolveAction() !== 'SUSPEND' || !end) {
      return true;
    }
    return new Date(end).getTime() > Date.now();
  });
  readonly categoryLabel = reportCategoryLabel;
  readonly targetLabel = reportTargetLabel;
  readonly offerStatusLabels = OFFER_STATUS_LABELS;

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.loadError.set(null);
    this.api
      .reports()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (items) => this.reports.set(items),
        error: () => this.loadError.set('No fue posible cargar los reportes.'),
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

  /** Cambia la acción elegida en el diálogo; una que el objetivo no admite se ignora. */
  selectAction(value: string): void {
    const report = this.resolving();
    const allowed = report !== null && this.actionsFor(report).some((option) => option.action === value);
    this.resolveAction.set(allowed ? (value as ReportAction) : '');
  }

  openContact(report: AdminReport): void {
    this.contactingReportId.set(report.id);
    this.setContactError(report.id, '');
    this.api
      .reportContact(report.id)
      .pipe(finalize(() => this.contactingReportId.set(null)))
      .subscribe({
        next: (contact) => {
          this.contacts.update((current) => ({ ...current, [report.id]: contact }));
          window.open(contact.whatsappUrl, '_blank', 'noopener,noreferrer');
        },
        error: (failure: unknown) =>
          this.setContactError(
            report.id,
            failure instanceof ApiFailure ? failure.message : 'No fue posible abrir el contacto.',
          ),
      });
  }

  /** Resolver: el diálogo ofrece la acción sobre el objetivo y la fecha de fin, y pide el motivo. */
  resolve(report: AdminReport): void {
    this.resolving.set(report);
    this.resolveAction.set('');
    this.suspensionEnd.set('');
    this.dialogs
      .open({
        title: `Resolver el reporte ${this.subjectOf(report)}`,
        description: 'Quien reportó leerá este motivo y, si eliges una acción sobre el objetivo, también la persona afectada.',
        confirmLabel: 'Resolver',
        body: this.resolveFields,
        canConfirm: this.canResolve,
        reason: this.reason('Motivo de la resolución'),
        run: ({ reason }) => {
          const action = this.resolveAction();
          return this.api.resolveReport(
            report.id,
            'RESOLVE',
            reason,
            action || undefined,
            action === 'SUSPEND' ? this.suspensionEndIso() : undefined,
          );
        },
        successMessage: () => 'Reporte resuelto.',
        returnFocus: () => this.firstButtonOfRow(report.id),
      })
      .subscribe((resolved) => this.remove(resolved.id));
  }

  /** Descartar: sin campos propios; el reporte se cierra sin actuar sobre el objetivo. */
  dismiss(report: AdminReport): void {
    this.dialogs
      .open({
        title: `Descartar el reporte ${this.subjectOf(report)}`,
        description: 'Quien reportó leerá este motivo.',
        confirmLabel: 'Descartar',
        reason: this.reason('Motivo del descarte'),
        run: ({ reason }) => this.api.resolveReport(report.id, 'DISMISS', reason),
        successMessage: () => 'Reporte descartado.',
        returnFocus: () => this.firstButtonOfRow(report.id),
      })
      .subscribe((resolved) => this.remove(resolved.id));
  }

  /** El objetivo en el título del diálogo: «de «Oferta»», «de Ana Torres» o, sin resumen, «#12». */
  private subjectOf(report: AdminReport): string {
    const target = report.target;
    if (target && report.targetType === 'OFFER' && target.title) {
      return `de «${target.title}»`;
    }
    if (target && report.targetType === 'USER') {
      return `de ${target.accountName}`;
    }
    return `#${report.id}`;
  }

  private reason(label: string) {
    return {
      label,
      required: true,
      maxLength: MAX_REASON_LENGTH,
      missingMessage: 'Escribe el motivo de la resolución.',
    };
  }

  private suspensionEndIso(): string | null {
    const value = this.suspensionEnd();
    return value ? new Date(value).toISOString() : null;
  }

  private remove(reportId: number): void {
    this.reports.update((items) => items.filter((item) => item.id !== reportId));
  }

  private setContactError(reportId: number, text: string): void {
    this.contactErrors.update((current) => ({ ...current, [reportId]: text }));
  }

  /** El reporte sale de la lista al resolverlo: el foco va al primer botón de su fila o, si no queda, al encabezado. */
  private firstButtonOfRow(reportId: number): HTMLElement | null {
    return document.querySelector<HTMLElement>(`article[data-report-id="${reportId}"] button`);
  }

  setSuspensionEnd(value: string): void {
    this.suspensionEnd.set(value);
  }
}
