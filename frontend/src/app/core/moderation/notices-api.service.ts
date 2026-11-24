import { Injectable, inject } from '@angular/core';
import { HttpParams } from '@angular/common/http';
import { ApiHttpService } from '../http/api-http.service';
import { Page } from '../models/page.model';

/** Un aviso de moderación dirigido a la persona; `readAt` es nulo mientras no lo haya leído. */
export interface ModerationNotice {
  id: number; targetType: string; targetId: number; action: string; reason: string | null;
  createdAt: string; readAt: string | null;
}

/** Cuántos avisos propios siguen sin leer. */
export interface UnreadNotices { count: number; }

@Injectable({ providedIn: 'root' })
export class NoticesApiService {
  private readonly api = inject(ApiHttpService);

  /** Los avisos de la página pedida, del más reciente al más antiguo (el servidor ordena por fecha descendente). */
  mine(size: number, page = 0) {
    return this.api.get<Page<ModerationNotice>>('/notifications/mine', new HttpParams().set('page', page).set('size', size));
  }

  unreadCount() {
    return this.api.get<UnreadNotices>('/notifications/mine/unread-count');
  }

  /** Marca un aviso propio como leído; el servidor lo devuelve con `readAt` y repetirlo conserva la fecha. */
  markRead(id: number) {
    return this.api.patch<ModerationNotice, Record<string, never>>(`/notifications/${id}/read`, {});
  }

  /** Marca como leídos todos los avisos propios; no devuelve datos. */
  markAllRead() {
    return this.api.patch<null, Record<string, never>>('/notifications/mine/read', {});
  }
}
