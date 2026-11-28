import { Component, inject } from '@angular/core';
import { ToastSeverity } from '../../core/models/api.model';
import { ToastStore } from '../../core/stores/toast.store';

@Component({
  selector: 'app-toast-container',
  standalone: true,
  template: `
    <div
      class="pointer-events-none fixed top-4 right-4 z-50 flex w-full max-w-sm flex-col gap-3 px-4 sm:px-0"
      aria-live="polite"
    >
      @for (toast of toastStore.toasts(); track toast.id) {
        <div
          class="pointer-events-auto rounded-2xl border bg-white p-4 shadow-lg transition-all"
          [class]="containerBorder(toast.severity)"
        >
          <div class="flex items-start gap-3">
            <span
              class="mt-0.5 flex h-6 w-6 shrink-0 items-center justify-center rounded-full text-xs font-bold"
              [class]="iconBg(toast.severity)"
            >
              @switch (toast.severity) {
                @case ('success') { ✓ }
                @case ('error') { ! }
                @case ('warning') { ⚠ }
                @default { i }
              }
            </span>
            <div class="min-w-0 flex-1">
              <p class="text-sm font-semibold text-slate-900">{{ toast.title }}</p>
              <p class="mt-0.5 text-xs leading-relaxed text-slate-600">{{ toast.message }}</p>
              @if (toast.errorCode || toast.correlationId) {
                <div class="mt-2 flex flex-wrap gap-1.5">
                  @if (toast.errorCode) {
                    <span class="rounded-md bg-slate-100 px-1.5 py-0.5 font-mono text-[10px] font-medium text-slate-700">
                      {{ toast.errorCode }}
                    </span>
                  }
                  @if (toast.correlationId) {
                    <span class="rounded-md bg-slate-100 px-1.5 py-0.5 font-mono text-[10px] text-slate-500">
                      corr: {{ toast.correlationId.slice(0, 8) }}
                    </span>
                  }
                </div>
              }
            </div>
            <button
              type="button"
              (click)="toastStore.dismiss(toast.id)"
              class="rounded-lg p-1 text-slate-400 transition hover:bg-slate-100 hover:text-slate-600"
              aria-label="Dismiss notification"
            >
              ✕
            </button>
          </div>
        </div>
      }
    </div>
  `,
})
export class ToastContainerComponent {
  protected readonly toastStore = inject(ToastStore);

  protected containerBorder(severity: ToastSeverity): string {
    switch (severity) {
      case 'success':
        return 'border-emerald-200';
      case 'error':
        return 'border-rose-200';
      case 'warning':
        return 'border-amber-200';
      default:
        return 'border-indigo-200';
    }
  }

  protected iconBg(severity: ToastSeverity): string {
    switch (severity) {
      case 'success':
        return 'bg-emerald-100 text-emerald-700';
      case 'error':
        return 'bg-rose-100 text-rose-700';
      case 'warning':
        return 'bg-amber-100 text-amber-700';
      default:
        return 'bg-indigo-100 text-indigo-700';
    }
  }
}
