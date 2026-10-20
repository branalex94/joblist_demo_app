import { Injectable, inject } from '@angular/core';
import { ApiHttpService } from '../http/api-http.service';
import { AccountStatusResponse } from './auth-api.service';

@Injectable({ providedIn: 'root' })
export class AccountApiService {
  private readonly api = inject(ApiHttpService);

  getProfile() {
    return this.api.get<AccountStatusResponse>('/me');
  }

  updateProfile(fullName: string) {
    return this.api.patch<AccountStatusResponse, { fullName: string }>('/me', { fullName });
  }
}
