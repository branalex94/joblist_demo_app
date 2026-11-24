import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { ApiFailure } from '../../../../core/http/api-failure';
import { Page } from '../../../../core/models/page.model';
import { isOfferNotice, noticeLabel } from '../../../../core/moderation/notice-labels';
import { ModerationNotice, NoticesApiService } from '../../../../core/moderation/notices-api.service';
import { UnreadNoticesService } from '../../../../core/moderation/unread-notices.service';
import { BadgeComponent } from '../../../../shared/ui/badge/badge.component';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

/** Avisos por página. */
export const NOTICES_PAGE_SIZE = 10;

/**
 * «Mis avisos»: el historial de avisos de moderación de la persona, del más reciente al más antiguo. Abrir un aviso
 * nuevo lo marca como leído; «Marcar todos como leídos» marca todos los de la cuenta, incluidos los de otras páginas.
 */
@Component({
  selector: 'app-notices-page',
  standalone: true,
  imports: [
    DatePipe, RouterLink, BadgeComponent, ButtonComponent, CardComponent, ErrorStateComponent, LoadingStateComponent,
  ],
  templateUrl: './notices-page.component.html',
  styleUrl: './notices-page.component.css',
})
export class NoticesPageComponent implements OnInit {
  private readonly api = inject(NoticesApiService);
  private readonly unread = inject(UnreadNoticesService);
  protected readonly label = noticeLabel;
  protected readonly isOffer = isOfferNotice;

  readonly result = signal<Page<ModerationNotice> | null>(null);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);

  /** Aviso abierto, con su detalle a la vista. */
  readonly openId = signal<number | null>(null);
  /** Aviso que se está marcando como leído. */
  readonly markingId = signal<number | null>(null);
  readonly readError = signal<string | null>(null);

  readonly markingAll = signal(false);
  readonly markAllError = signal<string | null>(null);

  /** Hay algo por marcar si el conteo de la cuenta lo dice o si la página a la vista tiene avisos nuevos. */
  readonly hasUnread = computed(
    () => this.unread.count() > 0 || (this.result()?.content ?? []).some((notice) => notice.readAt === null),
  );

  ngOnInit(): void {
    this.load(0);
  }

  load(page: number): void {
    this.loading.set(true);
    this.error.set(null);
    this.openId.set(null);
    this.readError.set(null);
    this.api.mine(NOTICES_PAGE_SIZE, page).pipe(finalize(() => this.loading.set(false))).subscribe({
      next: (result) => this.result.set(result),
      error: (failure: unknown) =>
        this.error.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar tus avisos.'),
    });
  }

  /** Abre o cierra el detalle de un aviso; abrir uno nuevo lo marca como leído. */
  toggle(notice: ModerationNotice): void {
    if (this.openId() === notice.id) {
      this.openId.set(null);
      return;
    }
    this.openId.set(notice.id);
    this.readError.set(null);
    if (notice.readAt === null && this.markingId() === null) {
      this.markRead(notice);
    }
  }

  markAll(): void {
    if (this.markingAll()) return;
    this.markAllError.set(null);
    this.markingAll.set(true);
    this.api.markAllRead().pipe(finalize(() => this.markingAll.set(false))).subscribe({
      next: () => {
        const readAt = new Date().toISOString();
        this.result.update((current) => current && {
          ...current,
          content: current.content.map((notice) => notice.readAt === null ? { ...notice, readAt } : notice),
        });
        this.unread.markedAll();
      },
      error: (failure: unknown) =>
        this.markAllError.set(failure instanceof ApiFailure ? failure.message : 'No fue posible marcar tus avisos como leídos.'),
    });
  }

  private markRead(notice: ModerationNotice): void {
    this.markingId.set(notice.id);
    this.api.markRead(notice.id).pipe(finalize(() => this.markingId.set(null))).subscribe({
      next: (read) => {
        this.result.update((current) => current && {
          ...current,
          content: current.content.map((item) => item.id === read.id ? read : item),
        });
        this.unread.markedOne();
      },
      error: (failure: unknown) =>
        this.readError.set(failure instanceof ApiFailure ? failure.message : 'No fue posible marcar el aviso como leído.'),
    });
  }
}
