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

export interface ConfirmRecoveryRequest {
  phone: string;
  code: string;
  newPassword: string;
}

export interface AccountStatusResponse {
  id: number;
  fullName: string;
  phone: string;
  phoneVerified: boolean;
  status: string;
  roles: string[];
}

export interface CompanyVerificationRequest {
  companyName: string;
  taxId: string;
  checkDigit: string;
}

/** Estados de la verificación de empresa; `REVOKED` es una verificación vigente que moderación retiró. */
export type CompanyVerificationStatus = 'PENDING' | 'VERIFIED' | 'REJECTED' | 'REVOKED';

export interface CompanyVerificationResponse {
  id: number;
  accountId: number;
  requesterName: string;
  companyName: string;
  taxId: string;
  checkDigit: string;
  status: CompanyVerificationStatus;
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
    return this.api.post<{ status: string }, RegisterRequest>('/auth/register', request);
  }

  verifyPhone(request: { phone: string; code: string }) {
    return this.api.post<null, { phone: string; code: string }>('/auth/verify-phone', request);
  }

  resendVerification(phone: string) {
    return this.api.post<null, { phone: string }>('/auth/resend-verification', { phone });
  }

  startRecovery(phone: string) {
    return this.api.post<null, { phone: string }>('/auth/recovery', { phone });
  }

  confirmRecovery(request: ConfirmRecoveryRequest) {
    return this.api.post<null, ConfirmRecoveryRequest>('/auth/recovery/confirm', request);
  }

  refresh(refreshToken: string) {
    return this.api.post<TokenPair, { refreshToken: string }>('/auth/refresh', { refreshToken });
  }

  logout(refreshToken: string) {
    return this.api.post<null, { refreshToken: string }>('/auth/logout', { refreshToken });
  }
}
