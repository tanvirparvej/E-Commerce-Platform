import { Injectable, signal } from '@angular/core';
import { generateUuid } from '../utils/format';

const GUEST_TOKEN_STORAGE_KEY = 'ecom_guest_token';

@Injectable({ providedIn: 'root' })
export class GuestTokenService {
  private readonly _token = signal<string | null>(this.readStoredToken());
  readonly token = this._token.asReadonly();

  getOrCreateToken(): string {
    const current = this._token();
    if (current) {
      return current;
    }
    const fresh = generateUuid();
    this._token.set(fresh);
    this.writeStoredToken(fresh);
    return fresh;
  }

  clearToken(): void {
    this._token.set(null);
    try {
      localStorage.removeItem(GUEST_TOKEN_STORAGE_KEY);
    } catch {
      // Ignore storage failures in restricted contexts
    }
  }

  private readStoredToken(): string | null {
    try {
      const value = localStorage.getItem(GUEST_TOKEN_STORAGE_KEY);
      return value && value.trim().length > 0 ? value.trim() : null;
    } catch {
      return null;
    }
  }

  private writeStoredToken(value: string): void {
    try {
      localStorage.setItem(GUEST_TOKEN_STORAGE_KEY, value);
    } catch {
      // Ignore storage failures in restricted contexts
    }
  }
}
