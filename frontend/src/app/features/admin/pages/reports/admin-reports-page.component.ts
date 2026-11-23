import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';
import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { finalize } from 'rxjs';
import { RouterLink } from '@angular/router';
import { AdminApiService, AdminReport } from '../../../../core/admin/admin-api.service';
import { reportCategoryLabel, reportTargetLabel } from '../../../../core/moderation/report-labels';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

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
  readonly loading = signal(true);
  readonly resolvingReportId = signal<number | null>(null);
  readonly categoryLabel = reportCategoryLabel;
  readonly targetLabel = reportTargetLabel;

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

  resolve(report: AdminReport, decision: 'RESOLVE' | 'DISMISS'): void {
    const reason = this.reason().trim();
    if (!reason) {
      this.message.set('Escribe el motivo de resolución.');
      return;
    }

    this.resolvingReportId.set(report.id);
    this.message.set('');
    this.api
      .resolveReport(report.id, decision, reason)
      .pipe(finalize(() => this.resolvingReportId.set(null)))
      .subscribe({
        next: (resolved) => {
          this.message.set('Reporte actualizado.');
          this.reason.set('');
          this.reports.update((items) => items.filter((item) => item.id !== resolved.id));
        },
        error: () => this.message.set('No fue posible actualizar el reporte.'),
      });
  }
}
