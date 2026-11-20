import { Injectable, inject } from '@angular/core';
import { ApiHttpService } from '../http/api-http.service';

/** `CLOSED` lo asigna el sistema al cerrarse la oferta; la empresa no puede fijarlo. */
export type ApplicationStatus = 'SUBMITTED' | 'IN_REVIEW' | 'ACCEPTED' | 'REJECTED' | 'WITHDRAWN' | 'CLOSED';
export interface ApplicantApplication {
  id: number; offerId: number; offerTitle: string; status: ApplicationStatus; appliedAt: string;
}
export interface EmployerApplication extends ApplicantApplication {
  applicantName: string; contactAvailable: boolean;
}
export interface ApplicantContact { phone: string; whatsappUrl: string; }

@Injectable({ providedIn: 'root' })
export class ApplicationsApiService {
  private readonly api = inject(ApiHttpService);

  apply(offerId: number) { return this.api.post<ApplicantApplication, { offerId: number }>('/applications', { offerId }); }
  mine() { return this.api.getAllPages<ApplicantApplication>('/applications/mine'); }
  forOffer(offerId: number) { return this.api.getAllPages<EmployerApplication>(`/offers/${offerId}/applications`); }
  updateStatus(applicationId: number, status: ApplicationStatus) {
    return this.api.patch<EmployerApplication, { status: ApplicationStatus }>(`/applications/${applicationId}/status`, { status });
  }
  contact(applicationId: number) { return this.api.get<ApplicantContact>(`/applications/${applicationId}/contact`); }
}
