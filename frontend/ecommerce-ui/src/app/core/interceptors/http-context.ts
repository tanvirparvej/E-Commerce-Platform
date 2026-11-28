import { HttpContextToken } from '@angular/common/http';

/**
 * Set to true on requests that handle their own errors or should not trigger global error toasts.
 */
export const SKIP_ERROR_TOAST = new HttpContextToken<boolean>(() => false);

/**
 * Set to true on public/auth endpoints that do not require Authorization header.
 */
export const SKIP_AUTH_HEADER = new HttpContextToken<boolean>(() => false);
