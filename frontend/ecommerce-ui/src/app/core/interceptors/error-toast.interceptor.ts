import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { ProblemDetail } from '../models/api.model';
import { ToastStore } from '../stores/toast.store';
import { SKIP_ERROR_TOAST } from './http-context';

function parseProblemDetail(error: HttpErrorResponse): ProblemDetail | null {
  if (error.error && typeof error.error === 'object') {
    return error.error as ProblemDetail;
  }
  if (typeof error.error === 'string') {
    try {
      const parsed = JSON.parse(error.error) as unknown;
      if (parsed && typeof parsed === 'object') {
        return parsed as ProblemDetail;
      }
    } catch {
      return null;
    }
  }
  return null;
}

export const errorToastInterceptor: HttpInterceptorFn = (req, next) => {
  const toastStore = inject(ToastStore);

  return next(req).pipe(
    catchError((err: unknown) => {
      if (err instanceof HttpErrorResponse && !req.context.get(SKIP_ERROR_TOAST)) {
        const problem = parseProblemDetail(err);
        const fieldErrors = problem?.fieldErrors
          ? Object.entries(problem.fieldErrors)
              .map(([field, msg]) => `${field}: ${msg}`)
              .join(' • ')
          : '';

        const title = problem?.title || (err.status ? `Request Error (${err.status})` : 'Network Error');
        const message =
          fieldErrors ||
          problem?.detail ||
          err.message ||
          'Unable to communicate with the platform gateway.';

        toastStore.error(title, message, problem?.errorCode, problem?.correlationId);
      }
      return throwError(() => err);
    })
  );
};
