import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { BehaviorSubject, Observable, catchError, filter, switchMap, take, throwError } from 'rxjs';
import { AuthStore } from '../stores/auth.store';
import { SKIP_AUTH_HEADER } from './http-context';

let isRefreshing = false;
const refreshTokenSubject = new BehaviorSubject<string | null>(null);

function attachBearerToken(req: HttpRequest<unknown>, token: string): HttpRequest<unknown> {
  return req.clone({
    setHeaders: {
      Authorization: `Bearer ${token}`,
    },
  });
}

function handle401Error(
  req: HttpRequest<unknown>,
  next: Parameters<HttpInterceptorFn>[1],
  authStore: AuthStore,
  router: Router
): Observable<never> | ReturnType<HttpInterceptorFn> {
  if (!authStore.refreshToken()) {
    authStore.clearSession();
    return throwError(() => new HttpErrorResponse({ status: 401, statusText: 'Unauthorized' }));
  }

  if (!isRefreshing) {
    isRefreshing = true;
    refreshTokenSubject.next(null);

    return authStore.refreshTokens().pipe(
      switchMap((tokens) => {
        isRefreshing = false;
        refreshTokenSubject.next(tokens.accessToken);
        return next(attachBearerToken(req, tokens.accessToken));
      }),
      catchError((refreshErr) => {
        isRefreshing = false;
        refreshTokenSubject.next(null);
        authStore.clearSession();
        void router.navigate(['/auth/login']);
        return throwError(() => refreshErr);
      })
    );
  }

  return refreshTokenSubject.pipe(
    filter((token): token is string => token !== null),
    take(1),
    switchMap((token) => next(attachBearerToken(req, token)))
  );
}

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith('/api') || req.context.get(SKIP_AUTH_HEADER)) {
    return next(req);
  }

  const authStore = inject(AuthStore);
  const router = inject(Router);
  const token = authStore.accessToken();

  const authReq = token ? attachBearerToken(req, token) : req;

  return next(authReq).pipe(
    catchError((error: unknown) => {
      if (
        error instanceof HttpErrorResponse &&
        error.status === 401 &&
        !req.url.includes('/api/v1/auth/')
      ) {
        return handle401Error(req, next, authStore, router);
      }
      return throwError(() => error);
    })
  );
};
