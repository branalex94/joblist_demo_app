import { Injectable, inject } from '@angular/core';
import { ApiHttpService } from '../http/api-http.service';
import { ReportCategory, ReportTargetType } from './report-labels';

/** El cuerpo de `POST /reports`; la explicación se omite cuando está vacía. */
export interface CreateReportRequest {
  targetType: ReportTargetType;
  targetId: number;
  category: ReportCategory;
  explanation?: string;
}

/** El reporte recién registrado, como lo devuelve `POST /reports` (`201`). */
export interface ReportResponse {
  id: number;
  targetType: ReportTargetType;
  targetId: number;
  category: ReportCategory;
  status: string;
  createdAt: string;
}

@Injectable({ providedIn: 'root' })
export class ReportsApiService {
  private readonly api = inject(ApiHttpService);

  create(request: CreateReportRequest) {
    const explanation = request.explanation?.trim();
    const body: CreateReportRequest = {
      targetType: request.targetType,
      targetId: request.targetId,
      category: request.category,
    };
    if (explanation) {
      body.explanation = explanation;
    }
    return this.api.post<ReportResponse, CreateReportRequest>('/reports', body);
  }
}
