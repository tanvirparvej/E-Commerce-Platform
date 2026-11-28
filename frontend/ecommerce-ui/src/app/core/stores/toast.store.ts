import { Injectable, signal } from '@angular/core';
import { ToastMessage, ToastSeverity } from '../models/api.model';
import { generateUuid } from '../utils/format';

@Injectable({ providedIn: 'root' })
export class ToastStore {
  private readonly _toasts = signal<ToastMessage[]>([]);
  readonly toasts = this._toasts.asReadonly();

  show(
    severity: ToastSeverity,
    title: string,
    message: string,
    options?: { errorCode?: string; correlationId?: string; durationMs?: number }
  ): string {
    const id = generateUuid();
    const toast: ToastMessage = {
      id,
      severity,
      title,
      message,
      errorCode: options?.errorCode,
      correlationId: options?.correlationId,
    };

    this._toasts.update((list) => [...list.slice(-4), toast]);

    const duration = options?.durationMs ?? (severity === 'error' ? 7000 : 4500);
    if (duration > 0 && typeof window !== 'undefined') {
      window.setTimeout(() => this.dismiss(id), duration);
    }

    return id;
  }

  success(title: string, message: string): string {
    return this.show('success', title, message);
  }

  error(title: string, message: string, errorCode?: string, correlationId?: string): string {
    return this.show('error', title, message, { errorCode, correlationId });
  }

  warning(title: string, message: string): string {
    return this.show('warning', title, message);
  }

  info(title: string, message: string): string {
    return this.show('info', title, message);
  }

  dismiss(id: string): void {
    this._toasts.update((list) => list.filter((t) => t.id !== id));
  }

  clear(): void {
    this._toasts.set([]);
  }
}
