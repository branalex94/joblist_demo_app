import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ApplicationsApiService, ApplicantApplication } from '../../../../core/applications/applications-api.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';
import { ReportActionComponent } from '../../../../shared/ui/report-action/report-action.component';

@Component({
  selector: 'app-my-applications-page', standalone: true,
  imports: [DatePipe, RouterLink, CardComponent, ErrorStateComponent, LoadingStateComponent, ReportActionComponent],
  templateUrl: './my-applications-page.component.html',
  styleUrl: './my-applications-page.component.css',
})
export class MyApplicationsPageComponent implements OnInit {
  private readonly api = inject(ApplicationsApiService);
  readonly applications = signal<ApplicantApplication[]>([]);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.api.mine().subscribe({
      next: (items) => this.applications.set(items),
      error: (failure: unknown) => { this.error.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar tus postulaciones.'); this.loading.set(false); },
      complete: () => this.loading.set(false),
    });
  }
  statusLabel(status: ApplicantApplication['status']): string {
    return ({ SUBMITTED: 'Enviada', IN_REVIEW: 'En revisión', ACCEPTED: 'Aceptada', REJECTED: 'No seleccionada', WITHDRAWN: 'Retirada', CLOSED: 'Oferta cerrada' })[status];
  }
}
