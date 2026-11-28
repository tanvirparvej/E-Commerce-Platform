import { Component, computed, input } from '@angular/core';

@Component({
  selector: 'app-status-badge',
  standalone: true,
  template: `
    <span [class]="badgeClasses()">
      <span class="h-1.5 w-1.5 rounded-full bg-current"></span>
      {{ label() }}
    </span>
  `,
})
export class StatusBadgeComponent {
  readonly status = input.required<string>();

  protected readonly label = computed(() => this.status().replace(/_/g, ' '));

  protected readonly badgeClasses = computed(() => {
    const s = this.status().toUpperCase();
    const base = 'inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold tracking-wide';

    if (s === 'CONFIRMED' || s === 'DELIVERED' || s === 'SUCCEEDED' || s === 'IN_STOCK' || s === 'ACTIVE') {
      return `${base} bg-emerald-50 text-emerald-700 ring-1 ring-emerald-200`;
    }
    if (s === 'PENDING' || s === 'INVENTORY_RESERVED' || s === 'LABEL_CREATED') {
      return `${base} bg-amber-50 text-amber-700 ring-1 ring-amber-200`;
    }
    if (s === 'SHIPPED' || s === 'IN_TRANSIT' || s === 'OUT_FOR_DELIVERY') {
      return `${base} bg-indigo-50 text-indigo-700 ring-1 ring-indigo-200`;
    }
    if (s.includes('CANCEL') || s === 'FAILED' || s === 'OUT_OF_STOCK' || s === 'ARCHIVED') {
      return `${base} bg-rose-50 text-rose-700 ring-1 ring-rose-200`;
    }
    return `${base} bg-slate-100 text-slate-700 ring-1 ring-slate-200`;
  });
}
