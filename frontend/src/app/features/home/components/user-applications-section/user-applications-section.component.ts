import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ApplicantApplication, ApplicationsApiService } from '../../../../core/applications/applications-api.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';
import { applicationStatusLabel } from '../../home-labels';

/** Sección «Mis postulaciones» del dashboard de usuario: las cinco más recientes, con su estado, y el total. */
@Component({
  selector: 'app-user-applications-section',
  standalone: true,
  imports: [DatePipe, RouterLink, CardComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './user-applications-section.component.html',
  styleUrl: './user-applications-section.component.css',
})
export class UserApplicationsSectionComponent implements OnInit {
  private readonly api = inject(ApplicationsApiService);
  readonly applications = signal<ApplicantApplication[]>([]);
  readonly total = signal(0);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  protected readonly statusLabel = applicationStatusLabel;

  ngOnInit(): void {
    this.api.mineRecent(5).subscribe({
      next: (page) => { this.applications.set(page.content); this.total.set(page.page.totalElements); },
      error: (failure: unknown) => {
        this.error.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar tus postulaciones.');
        this.loading.set(false);
      },
      complete: () => this.loading.set(false),
    });
  }
}
