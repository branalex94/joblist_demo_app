import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { ApiFailure } from '../../../../core/http/api-failure';
import { ModerationNotice, NoticesApiService } from '../../../../core/moderation/notices-api.service';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

/**
 * Sección «Avisos de moderación»: los cinco más recientes con su motivo y su fecha. No distingue nuevos de leídos
 * porque el servidor no ofrece marcarlos como leídos.
 */
@Component({
  selector: 'app-user-notices-section',
  standalone: true,
  imports: [DatePipe, CardComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './user-notices-section.component.html',
  styleUrl: './user-notices-section.component.css',
})
export class UserNoticesSectionComponent implements OnInit {
  private readonly api = inject(NoticesApiService);
  readonly notices = signal<ModerationNotice[]>([]);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.api.mine(5).subscribe({
      next: (page) => this.notices.set(page.content),
      error: (failure: unknown) => {
        this.error.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar tus avisos.');
        this.loading.set(false);
      },
      complete: () => this.loading.set(false),
    });
  }
}
