import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ApplicantContact, ApplicationsApiService, ApplicationStatus, EmployerApplication } from '../../../../core/applications/applications-api.service';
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
  readonly offerId = signal(0);
  readonly applications = signal<EmployerApplication[]>([]);
  readonly contacts = signal<Record<number, ApplicantContact>>({});
  readonly loading = signal(true);
  readonly updatingApplicationId = signal<number | null>(null);
  readonly revealingApplicationId = signal<number | null>(null);
  readonly error = signal<string | null>(null);

  ngOnInit(): void {
    const offerId = Number(this.route.snapshot.paramMap.get('offerId'));
    if (!Number.isInteger(offerId) || offerId < 1) { this.error.set('La oferta solicitada no existe.'); this.loading.set(false); return; }
    this.offerId.set(offerId);
    this.load();
  }
  updateStatus(application: EmployerApplication, status: ApplicationStatus): void {
    if (this.updatingApplicationId() !== null || this.revealingApplicationId() !== null) return;
    this.error.set(null);
    this.updatingApplicationId.set(application.id);
    this.api.updateStatus(application.id, status).subscribe({
      next: (updated) => this.applications.update((items) => items.map((item) => item.id === updated.id ? updated : item)),
      error: (failure: unknown) => {
        this.error.set(failure instanceof ApiFailure ? failure.message : 'No se pudo actualizar la postulación.');
        this.updatingApplicationId.set(null);
      },
      complete: () => this.updatingApplicationId.set(null),
    });
  }
  revealContact(application: EmployerApplication): void {
    if (!application.contactAvailable || this.updatingApplicationId() !== null || this.revealingApplicationId() !== null) return;
    this.error.set(null);
    this.revealingApplicationId.set(application.id);
    this.api.contact(application.id).subscribe({
      next: (contact) => this.contacts.update((current) => ({ ...current, [application.id]: contact })),
      error: (failure: unknown) => {
        this.error.set(failure instanceof ApiFailure ? failure.message : 'No se pudo consultar el contacto.');
        this.revealingApplicationId.set(null);
      },
      complete: () => this.revealingApplicationId.set(null),
    });
  }
  statusLabel(status: ApplicationStatus): string {
    return ({ SUBMITTED: 'Enviada', IN_REVIEW: 'En revisión', ACCEPTED: 'Aceptada', REJECTED: 'No seleccionada', WITHDRAWN: 'Retirada', CLOSED: 'Oferta cerrada' })[status];
  }
  private load(): void {
    this.api.forOffer(this.offerId()).subscribe({
      next: (items) => this.applications.set(items),
      error: (failure: unknown) => { this.error.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar las postulaciones.'); this.loading.set(false); },
      complete: () => this.loading.set(false),
    });
  }
}
