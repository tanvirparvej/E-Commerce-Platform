import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CartStore } from '../../core/stores/cart.store';
import { MoneyPipe } from '../../core/utils/money.pipe';

@Component({
  selector: 'app-cart-drawer',
  standalone: true,
  imports: [RouterLink, MoneyPipe],
  template: `
    @if (cartStore.drawerOpen()) {
      <div class="fixed inset-0 z-40 flex justify-end">
        <div
          class="fixed inset-0 bg-slate-900/40 backdrop-blur-xs transition-opacity"
          (click)="cartStore.closeDrawer()"
        ></div>

        <aside
          class="relative z-50 flex h-full w-full max-w-md flex-col bg-white shadow-2xl"
          aria-label="Shopping Cart Drawer"
        >
          <div class="flex items-center justify-between border-b border-slate-200 px-6 py-4">
            <div>
              <h2 class="text-lg font-bold text-slate-900">Your Cart</h2>
              <p class="text-xs text-slate-500">{{ cartStore.totalQuantity() }} items</p>
            </div>
            <button
              type="button"
              (click)="cartStore.closeDrawer()"
              class="rounded-xl p-2 text-slate-400 transition hover:bg-slate-100 hover:text-slate-700"
              aria-label="Close cart drawer"
            >
              ✕
            </button>
          </div>

          <div class="flex-1 overflow-y-auto px-6 py-4">
            @if (cartStore.items().length === 0) {
              <div class="flex h-full flex-col items-center justify-center text-center">
                <div class="mb-3 flex h-14 w-14 items-center justify-center rounded-2xl bg-slate-100 text-2xl">
                  🛒
                </div>
                <p class="text-sm font-semibold text-slate-800">Your cart is empty</p>
                <p class="mt-1 text-xs text-slate-500">Explore our catalog to add items to your cart.</p>
                <a
                  routerLink="/products"
                  (click)="cartStore.closeDrawer()"
                  class="btn-primary mt-5"
                >
                  Browse Products
                </a>
              </div>
            } @else {
              <ul class="divide-y divide-slate-100">
                @for (item of cartStore.items(); track item.sku) {
                  <li class="flex gap-4 py-4">
                    <div class="h-18 w-18 shrink-0 overflow-hidden rounded-xl border border-slate-200 bg-slate-100">
                      @if (item.imageUrl) {
                        <img
                          [src]="item.imageUrl"
                          [alt]="item.productName"
                          class="h-full w-full object-cover"
                        />
                      } @else {
                        <div class="flex h-full w-full items-center justify-center text-xs font-semibold text-slate-400">
                          SKU
                        </div>
                      }
                    </div>
                    <div class="min-w-0 flex-1">
                      <div class="flex items-start justify-between gap-2">
                        <div>
                          <p class="truncate text-sm font-semibold text-slate-900">{{ item.productName }}</p>
                          <p class="font-mono text-[11px] text-slate-500">{{ item.sku }}</p>
                        </div>
                        <button
                          type="button"
                          (click)="removeItem(item.sku)"
                          class="text-xs font-medium text-rose-600 hover:text-rose-700"
                        >
                          Remove
                        </button>
                      </div>
                      <div class="mt-3 flex items-center justify-between">
                        <div class="inline-flex items-center rounded-lg border border-slate-200 bg-slate-50">
                          <button
                            type="button"
                            (click)="updateQty(item.sku, item.quantity - 1)"
                            [disabled]="cartStore.loading()"
                            class="px-2.5 py-1 text-sm font-semibold text-slate-600 hover:text-slate-900"
                          >
                            −
                          </button>
                          <span class="px-2.5 text-xs font-semibold text-slate-900">{{ item.quantity }}</span>
                          <button
                            type="button"
                            (click)="updateQty(item.sku, item.quantity + 1)"
                            [disabled]="cartStore.loading()"
                            class="px-2.5 py-1 text-sm font-semibold text-slate-600 hover:text-slate-900"
                          >
                            +
                          </button>
                        </div>
                        <p class="text-sm font-bold text-slate-900">
                          {{ item.lineTotalCents | money : item.currency }}
                        </p>
                      </div>
                    </div>
                  </li>
                }
              </ul>
            }
          </div>

          @if (cartStore.items().length > 0) {
            <div class="border-t border-slate-200 bg-slate-50 px-6 py-5">
              <div class="mb-4 flex items-center justify-between text-sm">
                <span class="font-medium text-slate-600">Subtotal</span>
                <span class="text-lg font-bold text-slate-900">
                  {{ cartStore.subtotalCents() | money : cartStore.currency() }}
                </span>
              </div>
              <div class="grid grid-cols-2 gap-3">
                <a
                  routerLink="/cart"
                  (click)="cartStore.closeDrawer()"
                  class="btn-secondary w-full"
                >
                  View Cart
                </a>
                <a
                  routerLink="/checkout"
                  (click)="cartStore.closeDrawer()"
                  class="btn-primary w-full"
                >
                  Checkout
                </a>
              </div>
            </div>
          }
        </aside>
      </div>
    }
  `,
})
export class CartDrawerComponent {
  protected readonly cartStore = inject(CartStore);

  protected updateQty(sku: string, quantity: number): void {
    this.cartStore.updateItem(sku, quantity).subscribe();
  }

  protected removeItem(sku: string): void {
    this.cartStore.removeItem(sku).subscribe();
  }
}
