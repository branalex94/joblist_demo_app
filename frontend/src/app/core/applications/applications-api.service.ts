import { Injectable, inject } from '@angular/core';
import { HttpParams } from '@angular/common/http';
import { map } from 'rxjs';
import { ApiHttpService } from '../http/api-http.service';
import { Page } from '../models/page.model';

/** `CLOSED` lo asigna el sistema al cerrarse la oferta; la empresa no puede fijarlo. */
export type ApplicationStatus = 'SUBMITTED' | 'IN_REVIEW' | 'ACCEPTED' | 'REJECTED' | 'WITHDRAWN' | 'CLOSED';
export interface ApplicantApplication {
  id: number; offerId: number; offerTitle: string; status: ApplicationStatus; appliedAt: string;
}
export interface EmployerApplication extends ApplicantApplication {
  applicantId: number; applicantName: string; contactAvailable: boolean;
}
export interface ApplicantContact { phone: string; whatsappUrl: string; }

@Injectable({ providedIn: 'root' })
export class ApplicationsApiService {
  private readonly api = inject(ApiHttpService);

  apply(offerId: number) { return this.api.post<ApplicantApplication, { offerId: number }>('/applications', { offerId }); }
  mine() { return this.api.getAllPages<ApplicantApplication>('/applications/mine'); }
  /** Las `size` postulaciones propias más recientes, con el total; para el dashboard. */
  mineRecent(size: number) {
    return this.api.get<Page<ApplicantApplication>>('/applications/mine', new HttpParams().set('page', 0).set('size', size));
  }
  /** La postulación propia a una oferta, o `null` si la persona no se ha postulado (una página vacía no es un error). */
  mineForOffer(offerId: number) {
    const params = new HttpParams().set('offerId', offerId).set('page', 0).set('size', 1);
    return this.api.get<Page<ApplicantApplication>>('/applications/mine', params).pipe(map((page) => page.content[0] ?? null));
  }
  forOffer(offerId: number) { return this.api.getAllPages<EmployerApplication>(`/offers/${offerId}/applications`); }
  updateStatus(applicationId: number, status: ApplicationStatus) {
    return this.api.patch<EmployerApplication, { status: ApplicationStatus }>(`/applications/${applicationId}/status`, { status });
  }
  contact(applicationId: number) { return this.api.get<ApplicantContact>(`/applications/${applicationId}/contact`); }
}
