import { HttpBackend, HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, catchError, finalize, map, of, tap, throwError } from 'rxjs';
import { SKIP_AUTH_HEADER, SKIP_ERROR_TOAST } from '../interceptors/http-context';
import {
  ApiResponse,
  AuthTokensResponse,
  JwtUser,
  LoginRequest,
  RegisterRequest,
} from '../models/api.model';
import { decodeJwt, isJwtExpired } from '../utils/format';

const ACCESS_TOKEN_KEY = 'ecom_access_token';
const REFRESH_TOKEN_KEY = 'ecom_refresh_token';

@Injectable({ providedIn: 'root' })
export class AuthStore {
  private readonly http = inject(HttpClient);
  private readonly httpBackend = inject(HttpBackend);
  private readonly rawHttp = new HttpClient(this.httpBackend);
  private readonly router = inject(Router);

  private readonly _accessToken = signal<string | null>(this.readStorage(ACCESS_TOKEN_KEY));
  private readonly _refreshToken = signal<string | null>(this.readStorage(REFRESH_TOKEN_KEY));
  private readonly _loading = signal(false);

  readonly accessToken = this._accessToken.asReadonly();
  readonly refreshToken = this._refreshToken.asReadonly();
  readonly loading = this._loading.asReadonly();

  readonly user = computed<JwtUser | null>(() => {
    const token = this._accessToken();
    return token ? decodeJwt(token) : null;
  });

  readonly isAuthenticated = computed(() => {
    const currentUser = this.user();
    if (!currentUser) {
      return false;
    }
    if (!isJwtExpired(currentUser)) {
      return true;
    }
    return Boolean(this._refreshToken());
  });

  readonly hasValidAccessToken = computed(() => {
    const currentUser = this.user();
    return Boolean(currentUser && !isJwtExpired(currentUser));
  });

  readonly roles = computed<string[]>(() => this.user()?.roles ?? []);

  readonly isAdminOrSeller = computed(() => {
    const userRoles = this.roles();
    return userRoles.includes('ROLE_ADMIN') || userRoles.includes('ROLE_SELLER');
  });

  login(payload: LoginRequest): Observable<AuthTokensResponse> {
    this._loading.set(true);
    return this.http
      .post<ApiResponse<AuthTokensResponse>>('/api/v1/auth/login', payload, {
        context: new HttpContext().set(SKIP_AUTH_HEADER, true),
      })
      .pipe(
        map((res) => res.data),
        tap((tokens) => this.setTokens(tokens)),
        finalize(() => this._loading.set(false))
      );
  }

  register(payload: RegisterRequest): Observable<AuthTokensResponse> {
    this._loading.set(true);
    return this.http
      .post<ApiResponse<AuthTokensResponse>>('/api/v1/auth/register', payload, {
        context: new HttpContext().set(SKIP_AUTH_HEADER, true),
      })
      .pipe(
        map((res) => res.data),
        tap((tokens) => this.setTokens(tokens)),
        finalize(() => this._loading.set(false))
      );
  }

  /**
   * Uses HttpBackend directly so refresh requests never re-enter authInterceptor.
   */
  refreshTokens(): Observable<AuthTokensResponse> {
    const currentRefreshToken = this._refreshToken();
    if (!currentRefreshToken) {
      return throwError(() => new Error('No refresh token available'));
    }

    return this.rawHttp
      .post<ApiResponse<AuthTokensResponse>>('/api/v1/auth/refresh', {
        refreshToken: currentRefreshToken,
      })
      .pipe(
        map((res) => res.data),
        tap((tokens) => this.setTokens(tokens))
      );
  }

  logout(redirectToLogin = false): Observable<void> {
    const refreshToken = this._refreshToken();
    const accessToken = this._accessToken();

    if (!accessToken && !refreshToken) {
      this.clearSession();
      if (redirectToLogin) {
        void this.router.navigate(['/auth/login']);
      }
      return of(void 0);
    }

    return this.http
      .post<ApiResponse<void>>(
        '/api/v1/auth/logout',
        refreshToken ? { refreshToken } : {},
        { context: new HttpContext().set(SKIP_ERROR_TOAST, true) }
      )
      .pipe(
        map(() => void 0),
        catchError(() => of(void 0)),
        tap(() => {
          this.clearSession();
          if (redirectToLogin) {
            void this.router.navigate(['/auth/login']);
          }
        })
      );
  }

  setTokens(tokens: AuthTokensResponse): void {
    this._accessToken.set(tokens.accessToken);
    this._refreshToken.set(tokens.refreshToken);
    this.writeStorage(ACCESS_TOKEN_KEY, tokens.accessToken);
    this.writeStorage(REFRESH_TOKEN_KEY, tokens.refreshToken);
  }

  clearSession(): void {
    this._accessToken.set(null);
    this._refreshToken.set(null);
    this.removeStorage(ACCESS_TOKEN_KEY);
    this.removeStorage(REFRESH_TOKEN_KEY);
  }

  private readStorage(key: string): string | null {
    try {
      return localStorage.getItem(key);
    } catch {
      return null;
    }
  }

  private writeStorage(key: string, value: string): void {
    try {
      localStorage.setItem(key, value);
    } catch {
      // Ignore storage errors
    }
  }

  private removeStorage(key: string): void {
    try {
      localStorage.removeItem(key);
    } catch {
      // Ignore storage errors
    }
  }
}
