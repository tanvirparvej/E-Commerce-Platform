import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ProductCard } from '../../../core/models/catalog.model';
import { MoneyPipe } from '../../../core/utils/money.pipe';
import { StatusBadgeComponent } from '../../../shared/components/status-badge.component';

@Component({
  selector: 'app-product-card',
  standalone: true,
  imports: [RouterLink, MoneyPipe, StatusBadgeComponent],
  template: `
    <a
      [routerLink]="['/products', product().slug]"
      class="group card-surface flex h-full flex-col overflow-hidden transition duration-200 hover:-translate-y-0.5 hover:border-indigo-200 hover:shadow-md"
    >
      <div class="relative aspect-4/3 w-full overflow-hidden bg-slate-100">
        @if (product().primaryImage) {
          <img
            [src]="product().primaryImage"
            [alt]="product().name"
            class="h-full w-full object-cover transition duration-300 group-hover:scale-105"
          />
        } @else {
          <div class="flex h-full w-full items-center justify-center bg-gradient-to-br from-slate-100 to-slate-200 text-xs font-bold tracking-wider text-slate-400 uppercase">
            No Image
          </div>
        }
        <div class="absolute top-3 left-3">
          <app-status-badge [status]="product().inStock ? 'IN_STOCK' : 'OUT_OF_STOCK'" />
        </div>
      </div>

      <div class="flex flex-1 flex-col p-4">
        <div class="flex items-center justify-between gap-2 text-[11px] font-semibold tracking-wide text-slate-500 uppercase">
          <span class="truncate">{{ product().brandName || 'NovaCart' }}</span>
          <span class="truncate text-indigo-600">{{ product().categoryPath }}</span>
        </div>

        <h3 class="mt-1.5 line-clamp-2 text-sm font-bold text-slate-900 group-hover:text-indigo-700">
          {{ product().name }}
        </h3>

        <div class="mt-auto flex items-baseline justify-between pt-4">
          <div class="text-base font-extrabold text-slate-900">
            {{ product().minPriceCents | money : product().currency }}
            @if (product().maxPriceCents > product().minPriceCents) {
              <span class="text-xs font-medium text-slate-500">
                – {{ product().maxPriceCents | money : product().currency }}
              </span>
            }
          </div>
          <span class="text-xs font-semibold text-indigo-600 group-hover:translate-x-0.5 transition">
            View →
          </span>
        </div>
      </div>
    </a>
  `,
})
export class ProductCardComponent {
  readonly product = input.required<ProductCard>();
}
