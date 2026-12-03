import { Component, OnInit, inject, signal } from '@angular/core';
import { finalize } from 'rxjs';
import { DatePipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ApplicantContact, ApplicationsApiService, ApplicationStatus, EmployerApplication } from '../../../../core/applications/applications-api.service';
import { ActionDialogService } from '../../../../core/feedback/action-dialog.service';
import { ToastService } from '../../../../core/feedback/toast.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';
import { ReportActionComponent } from '../../../../shared/ui/report-action/report-action.component';

@Component({
  selector: 'app-employer-applications-page', standalone: true,
  imports: [
    DatePipe,
    RouterLink,
    ButtonComponent,
    CardComponent,
    ErrorStateComponent,
    LoadingStateComponent,
    ReportActionComponent,
  ],
  templateUrl: './employer-applications-page.component.html',
  styleUrl: './employer-applications-page.component.css',
})
export class EmployerApplicationsPageComponent implements OnInit {
  private readonly api = inject(ApplicationsApiService);
  private readonly route = inject(ActivatedRoute);
  private readonly dialogs = inject(ActionDialogService);
  private readonly toasts = inject(ToastService);
  readonly offerId = signal(0);
  readonly applications = signal<EmployerApplication[]>([]);
  readonly contacts = signal<Record<number, ApplicantContact>>({});
  readonly loading = signal(true);
  readonly updatingApplicationId = signal<number | null>(null);
  readonly revealingApplicationId = signal<number | null>(null);
  /** El error de carga se queda en la pantalla; el resultado de una acción lo informa un toast. */
  readonly loadError = signal<string | null>(null);

  ngOnInit(): void {
    const offerId = Number(this.route.snapshot.paramMap.get('offerId'));
    if (!Number.isInteger(offerId) || offerId < 1) { this.loadError.set('La oferta solicitada no existe.'); this.loading.set(false); return; }
    this.offerId.set(offerId);
    this.load();
  }
  /** Aceptar no se puede deshacer: la postulación pasa a «Aceptada» y la persona lo ve en «Mis postulaciones». */
  accept(application: EmployerApplication): void {
    this.confirmDecision(application, 'ACCEPTED', {
      title: `Aceptar a ${application.applicantName}`,
      confirmLabel: 'Aceptar',
      consequence: 'La postulación pasará a «Aceptada» y no se podrá cambiar. La persona verá el estado en «Mis postulaciones».',
      done: `Se aceptó a ${application.applicantName}.`,
    });
  }

  /** No seleccionar tampoco se puede deshacer: la postulación pasa a «No seleccionada». */
  reject(application: EmployerApplication): void {
    this.confirmDecision(application, 'REJECTED', {
      title: `No seleccionar a ${application.applicantName}`,
      confirmLabel: 'No seleccionar',
      consequence: 'La postulación pasará a «No seleccionada» y no se podrá cambiar. La persona verá el estado en «Mis postulaciones».',
      done: `${application.applicantName} quedó como «No seleccionada».`,
      danger: true,
    });
  }

  /** Marcar en revisión es un paso intermedio que no cierra la postulación: un clic directo con un toast. */
  markInReview(application: EmployerApplication): void {
    if (this.updatingApplicationId() !== null || this.revealingApplicationId() !== null) return;
    this.updatingApplicationId.set(application.id);
    this.api.updateStatus(application.id, 'IN_REVIEW').pipe(finalize(() => this.updatingApplicationId.set(null))).subscribe({
      next: (updated) => {
        this.replace(updated);
        this.toasts.success(`La postulación de ${application.applicantName} quedó en revisión.`);
      },
      error: (failure: unknown) =>
        this.toasts.error(failure instanceof ApiFailure ? failure.message : 'No se pudo actualizar la postulación.'),
    });
  }

  revealContact(application: EmployerApplication): void {
    if (!application.contactAvailable || this.updatingApplicationId() !== null || this.revealingApplicationId() !== null) return;
    this.revealingApplicationId.set(application.id);
    this.api.contact(application.id).pipe(finalize(() => this.revealingApplicationId.set(null))).subscribe({
      next: (contact) => this.contacts.update((current) => ({ ...current, [application.id]: contact })),
      error: (failure: unknown) =>
        this.toasts.error(failure instanceof ApiFailure ? failure.message : 'No se pudo consultar el contacto.'),
    });
  }

  statusLabel(status: ApplicationStatus): string {
    return ({ SUBMITTED: 'Enviada', IN_REVIEW: 'En revisión', ACCEPTED: 'Aceptada', REJECTED: 'No seleccionada', WITHDRAWN: 'Retirada', CLOSED: 'Oferta cerrada' })[status];
  }
  private load(): void {
    this.api.forOffer(this.offerId()).pipe(finalize(() => this.loading.set(false))).subscribe({
      next: (items) => this.applications.set(items),
      error: (failure: unknown) =>
        this.loadError.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar las postulaciones.'),
    });
  }

  private confirmDecision(
    application: EmployerApplication,
    status: 'ACCEPTED' | 'REJECTED',
    texts: { title: string; confirmLabel: string; consequence: string; done: string; danger?: boolean },
  ): void {
    this.dialogs
      .open({
        title: texts.title,
        description: texts.consequence,
        confirmLabel: texts.confirmLabel,
        tone: texts.danger ? 'danger' : 'default',
        run: () => this.api.updateStatus(application.id, status),
        successMessage: () => texts.done,
        returnFocus: () => this.firstControlOf(application.id),
      })
      .subscribe((updated) => this.replace(updated));
  }

  private replace(updated: EmployerApplication): void {
    this.applications.update((items) => items.map((item) => (item.id === updated.id ? updated : item)));
  }

  /** Decidir quita los botones de estado: el foco va al primer control que quede en la tarjeta. */
  private firstControlOf(applicationId: number): HTMLElement | null {
    return document.querySelector<HTMLElement>(
      `[data-application-id="${applicationId}"] button, [data-application-id="${applicationId}"] a`,
    );
  }
}
