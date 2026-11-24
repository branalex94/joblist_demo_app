import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { ApiFailure } from '../../../../core/http/api-failure';
import { noticeLabel } from '../../../../core/moderation/notice-labels';
import { ModerationNotice, NoticesApiService } from '../../../../core/moderation/notices-api.service';
import { BadgeComponent } from '../../../../shared/ui/badge/badge.component';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

/**
 * Sección «Avisos de moderación»: los cinco más recientes con lo ocurrido, su motivo y su fecha, distinguiendo los
 * nuevos de los leídos, y un enlace a `/notices` para verlos todos. Verlos aquí no los marca como leídos.
 */
@Component({
  selector: 'app-user-notices-section',
  standalone: true,
  imports: [DatePipe, RouterLink, BadgeComponent, CardComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './user-notices-section.component.html',
  styleUrl: './user-notices-section.component.css',
})
export class UserNoticesSectionComponent implements OnInit {
  private readonly api = inject(NoticesApiService);
  protected readonly label = noticeLabel;
  readonly notices = signal<ModerationNotice[]>([]);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.api.mine(5).pipe(finalize(() => this.loading.set(false))).subscribe({
      next: (page) => this.notices.set(page.content),
      error: (failure: unknown) =>
        this.error.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar tus avisos.'),
    });
  }
}
