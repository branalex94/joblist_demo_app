import { Injectable, inject } from '@angular/core';
import { ApiHttpService } from '../http/api-http.service';
import { CompanyVerificationRequest, CompanyVerificationResponse } from './auth-api.service';

@Injectable({ providedIn: 'root' })
export class CompanyVerificationApiService {
  private readonly api = inject(ApiHttpService);

  getOwn() {
    return this.api.get<CompanyVerificationResponse>('/me/company-verification');
  }

  requestVerification(request: CompanyVerificationRequest) {
    return this.api.post<CompanyVerificationResponse, CompanyVerificationRequest>('/me/company-verification', request);
  }
}
