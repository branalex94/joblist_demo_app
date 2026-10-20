import { Injectable, inject } from '@angular/core';
import { ApiHttpService } from '../http/api-http.service';
import { TokenPair } from './token-pair.model';
import { LoginRequest } from './login-request.model';

export interface RegisterRequest {
  fullName: string;
  phone: string;
  password: string;
  termsAccepted: boolean;
}

export interface AccountStatusResponse {
  fullName: string;
  phone: string;
  phoneVerified: boolean;
  status: string;
}

export interface CompanyVerificationRequest {
  companyName: string;
  taxId: string;
}

export interface CompanyVerificationResponse {
  id: number;
  accountId: number;
  companyName: string;
  taxId: string;
  status: 'PENDING' | 'VERIFIED' | 'REJECTED';
  reviewReason: string | null;
  submittedAt: string;
  reviewedAt: string | null;
  reviewedBy: string | null;
}

@Injectable({ providedIn: 'root' })
export class AuthApiService {
  private readonly api = inject(ApiHttpService);

  login(credentials: LoginRequest) {
    return this.api.post<TokenPair, LoginRequest>('/auth/login', credentials);
  }

  register(request: RegisterRequest) {
    return this.api.post<{ message: string; status: string }, RegisterRequest>('/auth/register', request);
  }

  verifyPhone(request: { phone: string; code: string }) {
    return this.api.post<{ message: string }, { phone: string; code: string }>('/auth/verify-phone', request);
  }

  resendVerification(phone: string) {
    return this.api.post<{ message: string }, { phone: string }>('/auth/resend-verification', { phone });
  }

  refresh(refreshToken: string) {
    return this.api.post<TokenPair, { refreshToken: string }>('/auth/refresh', { refreshToken });
  }

  logout(refreshToken: string) {
    return this.api.post<void, { refreshToken: string }>('/auth/logout', { refreshToken });
  }
}
