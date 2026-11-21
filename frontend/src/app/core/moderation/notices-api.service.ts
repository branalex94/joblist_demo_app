import { Injectable, inject } from '@angular/core';
import { HttpParams } from '@angular/common/http';
import { ApiHttpService } from '../http/api-http.service';
import { Page } from '../models/page.model';

/** Un aviso de moderación dirigido a la persona; el backend no ofrece marcarlo como leído. */
export interface ModerationNotice {
  id: number; targetType: string; targetId: number; action: string; reason: string | null;
  createdAt: string; readAt: string | null;
}

@Injectable({ providedIn: 'root' })
export class NoticesApiService {
  private readonly api = inject(ApiHttpService);

  /** Los `size` avisos más recientes (el servidor ordena por fecha descendente). */
  mine(size: number) {
    return this.api.get<Page<ModerationNotice>>('/notifications/mine', new HttpParams().set('page', 0).set('size', size));
  }
}
