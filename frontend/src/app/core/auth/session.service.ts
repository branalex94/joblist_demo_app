import { isPlatformBrowser } from '@angular/common';
import { Injectable, PLATFORM_ID, inject, signal } from '@angular/core';
import { Observable, catchError, finalize, map, of, shareReplay, tap, throwError } from 'rxjs';
import { AuthApiService } from './auth-api.service';
import { LoginRequest } from './login-request.model';
import { TokenPair } from './token-pair.model';

const REFRESH_TOKEN_KEY = 'bolsa-trabajo.refresh-token';

@Injectable({ providedIn: 'root' })
export class SessionService {
  private readonly authApi = inject(AuthApiService);
  private readonly platformId = inject(PLATFORM_ID);
  private readonly accessToken = signal<string | null>(null);
  private refreshInFlight?: Observable<string>;

  readonly isAuthenticated = this.accessToken.asReadonly();

  getAccessToken(): string | null {
    return this.accessToken();
  }

  login(credentials: LoginRequest): Observable<void> {
    return this.authApi.login(credentials).pipe(tap((tokens) => this.accept(tokens)), map(() => undefined));
  }

  restore(): Observable<void> {
    if (!this.readRefreshToken()) {
      return of(undefined);
    }
    return this.refreshAccessToken().pipe(
      map(() => undefined),
      catchError(() => {
        this.clear();
        return of(undefined);
      }),
    );
  }

  refreshAccessToken(): Observable<string> {
    if (this.refreshInFlight) {
      return this.refreshInFlight;
    }

    const refreshToken = this.readRefreshToken();
    if (!refreshToken) {
      this.clear();
      return throwError(() => new Error('No existe una sesión renovable.'));
    }

    this.refreshInFlight = this.authApi.refresh(refreshToken).pipe(
      tap((tokens) => this.accept(tokens)),
      map((tokens) => tokens.accessToken),
      catchError((error: unknown) => {
        this.clear();
        return throwError(() => error);
      }),
      finalize(() => this.refreshInFlight = undefined),
      shareReplay({ bufferSize: 1, refCount: false }),
    );
    return this.refreshInFlight;
  }

  logout(): Observable<void> {
    const refreshToken = this.readRefreshToken();
    if (!refreshToken) {
      this.clear();
      return of(undefined);
    }
    return this.authApi.logout(refreshToken).pipe(
      map(() => undefined),
      catchError(() => of(undefined)),
      finalize(() => this.clear()),
    );
  }

  private accept(tokens: TokenPair): void {
    this.accessToken.set(tokens.accessToken);
    this.writeRefreshToken(tokens.refreshToken);
  }

  private clear(): void {
    this.accessToken.set(null);
    this.writeRefreshToken(null);
  }

  private readRefreshToken(): string | null {
    return isPlatformBrowser(this.platformId) ? window.sessionStorage.getItem(REFRESH_TOKEN_KEY) : null;
  }

  private writeRefreshToken(value: string | null): void {
    if (!isPlatformBrowser(this.platformId)) {
      return;
    }
    if (value) {
      window.sessionStorage.setItem(REFRESH_TOKEN_KEY, value);
    } else {
      window.sessionStorage.removeItem(REFRESH_TOKEN_KEY);
    }
  }
}
