import { Component, OnInit, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CartStore } from '../../../core/stores/cart.store';
import { MoneyPipe } from '../../../core/utils/money.pipe';

@Component({
  selector: 'app-cart-page',
  standalone: true,
  imports: [RouterLink, MoneyPipe],
  template: `
    <div class="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
      <div class="mb-6 flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 class="text-2xl font-black text-slate-900 sm:text-3xl">Shopping Cart</h1>
          <p class="mt-1 text-sm text-slate-500">
            {{ cartStore.totalQuantity() }} items • Guest carts automatically merge upon sign-in
          </p>
        </div>

        @if (cartStore.items().length > 0) {
          <button
            type="button"
            (click)="clearCart()"
            [disabled]="cartStore.loading()"
            class="btn-secondary text-rose-600 hover:bg-rose-50"
          >
            Clear Cart
          </button>
        }
      </div>

      @if (cartStore.items().length === 0) {
        <div class="card-surface p-14 text-center">
          <p class="text-lg font-bold text-slate-900">Your cart is currently empty</p>
          <p class="mt-1 text-sm text-slate-500">Browse the catalog to add products before checking out.</p>
          <a routerLink="/products" class="btn-primary mt-6">Browse Catalog</a>
        </div>
      } @else {
        <div class="grid grid-cols-1 gap-8 lg:grid-cols-12">
          <div class="lg:col-span-8">
            <div class="card-surface divide-y divide-slate-100 overflow-hidden">
              @for (item of cartStore.items(); track item.sku) {
                <div class="flex flex-col gap-4 p-5 sm:flex-row sm:items-center sm:justify-between">
                  <div class="flex items-center gap-4">
                    <div class="h-20 w-20 shrink-0 overflow-hidden rounded-2xl border border-slate-200 bg-slate-100">
                      @if (item.imageUrl) {
                        <img [src]="item.imageUrl" [alt]="item.productName" class="h-full w-full object-cover" />
                      } @else {
                        <div class="flex h-full w-full items-center justify-center text-xs font-bold text-slate-400">
                          SKU
                        </div>
                      }
                    </div>
                    <div>
                      <h2 class="text-base font-bold text-slate-900">{{ item.productName }}</h2>
                      <p class="mt-0.5 font-mono text-xs text-slate-500">{{ item.sku }}</p>
                      <p class="mt-1 text-sm font-semibold text-indigo-700">
                        {{ item.unitPriceCents | money : item.currency }} each
                      </p>
                    </div>
                  </div>

                  <div class="flex items-center justify-between gap-6 sm:justify-end">
                    <div class="inline-flex items-center rounded-xl border border-slate-200 bg-slate-50">
                      <button
                        type="button"
                        (click)="updateQty(item.sku, item.quantity - 1)"
                        [disabled]="cartStore.loading()"
                        class="px-3 py-1.5 text-sm font-bold text-slate-700 hover:text-slate-900"
                      >
                        −
                      </button>
                      <span class="min-w-8 text-center text-sm font-bold text-slate-900">{{ item.quantity }}</span>
                      <button
                        type="button"
                        (click)="updateQty(item.sku, item.quantity + 1)"
                        [disabled]="cartStore.loading()"
                        class="px-3 py-1.5 text-sm font-bold text-slate-700 hover:text-slate-900"
                      >
                        +
                      </button>
                    </div>

                    <div class="text-right">
                      <p class="text-base font-extrabold text-slate-900">
                        {{ item.lineTotalCents | money : item.currency }}
                      </p>
                      <button
                        type="button"
                        (click)="remove(item.sku)"
                        class="mt-1 text-xs font-semibold text-rose-600 hover:text-rose-700"
                      >
                        Remove
                      </button>
                    </div>
                  </div>
                </div>
              }
            </div>
          </div>

          <aside class="lg:col-span-4">
            <div class="card-surface sticky top-24 p-6">
              <h2 class="text-lg font-extrabold text-slate-900">Order Summary</h2>
              <dl class="mt-5 space-y-3 border-b border-slate-100 pb-5 text-sm">
                <div class="flex justify-between text-slate-600">
                  <dt>Distinct Items</dt>
                  <dd class="font-semibold text-slate-900">{{ cartStore.itemCount() }}</dd>
                </div>
                <div class="flex justify-between text-slate-600">
                  <dt>Total Units</dt>
                  <dd class="font-semibold text-slate-900">{{ cartStore.totalQuantity() }}</dd>
                </div>
                <div class="flex justify-between text-slate-600">
                  <dt>Estimated Subtotal</dt>
                  <dd class="text-base font-extrabold text-slate-900">
                    {{ cartStore.subtotalCents() | money : cartStore.currency() }}
                  </dd>
                </div>
              </dl>

              <p class="mt-4 text-xs text-slate-500">
                Final taxes, shipping, and authoritative catalog prices are verified server-side on order placement.
              </p>

              <a routerLink="/checkout" class="btn-primary mt-6 w-full py-3">
                Proceed to Checkout
              </a>
              <a routerLink="/products" class="btn-secondary mt-3 w-full">
                Continue Shopping
              </a>
            </div>
          </aside>
        </div>
      }
    </div>
  `,
})
export class CartPageComponent implements OnInit {
  protected readonly cartStore = inject(CartStore);

  ngOnInit(): void {
    this.cartStore.loadCart(true).subscribe();
  }

  protected updateQty(sku: string, quantity: number): void {
    this.cartStore.updateItem(sku, quantity).subscribe();
  }

  protected remove(sku: string): void {
    this.cartStore.removeItem(sku).subscribe();
  }

  protected clearCart(): void {
    this.cartStore.clearCart().subscribe();
  }
}
