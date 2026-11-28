import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { catchError, forkJoin, map, of } from 'rxjs';
import { CheckoutSummary, ShippingAddress } from '../../../core/models/cart-order.model';
import { Address } from '../../../core/models/user-inventory.model';
import { OrderApiService } from '../../../core/services/order-api.service';
import { UserApiService } from '../../../core/services/user-api.service';
import { CartStore } from '../../../core/stores/cart.store';
import { ToastStore } from '../../../core/stores/toast.store';
import { generateUuid } from '../../../core/utils/format';
import { MoneyPipe } from '../../../core/utils/money.pipe';

@Component({
  selector: 'app-checkout-page',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, MoneyPipe],
  template: `
    <div class="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
      <div class="mb-6 flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 class="text-2xl font-black text-slate-900 sm:text-3xl">Checkout</h1>
          <p class="mt-1 text-sm text-slate-500">
            Idempotent Saga order placement with live stock verification
          </p>
        </div>

        <div class="flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3 py-1.5 text-xs">
          <span class="font-semibold text-slate-500">Idempotency-Key:</span>
          <code class="font-mono text-indigo-700">{{ idempotencyKey().slice(0, 13) }}...</code>
          <button
            type="button"
            (click)="regenerateKey()"
            class="rounded-md bg-slate-100 px-2 py-0.5 font-semibold text-slate-700 hover:bg-slate-200"
          >
            New Key
          </button>
        </div>
      </div>

      @if (loading()) {
        <div class="grid grid-cols-1 gap-8 lg:grid-cols-12">
          <div class="h-96 animate-pulse rounded-2xl bg-slate-200 lg:col-span-8"></div>
          <div class="h-72 animate-pulse rounded-2xl bg-slate-200 lg:col-span-4"></div>
        </div>
      } @else if (summary()?.items?.length === 0) {
        <div class="card-surface p-12 text-center">
          <h2 class="text-lg font-bold text-slate-900">Your cart is empty</h2>
          <p class="mt-1 text-sm text-slate-500">Add items before initiating checkout.</p>
          <a routerLink="/products" class="btn-primary mt-5">Browse Products</a>
        </div>
      } @else {
        @let s = summary()!;

        @if (s.hasStockWarnings && s.stockWarnings.length > 0) {
          <div class="mb-6 rounded-2xl border border-amber-200 bg-amber-50 p-4">
            <h2 class="text-sm font-bold text-amber-900">Stock Availability Warnings</h2>
            <ul class="mt-2 space-y-1 text-xs text-amber-800">
              @for (w of s.stockWarnings; track w.sku) {
                <li>• {{ w.productName }} ({{ w.sku }}): {{ w.message }}</li>
              }
            </ul>
          </div>
        }

        <div class="grid grid-cols-1 gap-8 lg:grid-cols-12">
          <div class="space-y-6 lg:col-span-8">
            <!-- Saved Address Picker -->
            @if (s.addresses.length > 0) {
              <section class="card-surface p-6">
                <div class="flex items-center justify-between">
                  <h2 class="text-lg font-extrabold text-slate-900">Saved Shipping Addresses</h2>
                  <button
                    type="button"
                    (click)="useCustomAddress()"
                    class="text-xs font-semibold text-indigo-600 hover:text-indigo-700"
                  >
                    + Enter Custom Address
                  </button>
                </div>

                <div class="mt-4 grid grid-cols-1 gap-3 sm:grid-cols-2">
                  @for (addr of s.addresses; track addr.id) {
                    <button
                      type="button"
                      (click)="selectSavedAddress(addr)"
                      class="rounded-2xl border p-4 text-left transition"
                      [class]="
                        selectedAddressId() === addr.id
                          ? 'border-indigo-600 bg-indigo-50/50 ring-2 ring-indigo-600/20'
                          : 'border-slate-200 hover:border-slate-300'
                      "
                    >
                      <div class="flex items-center justify-between">
                        <span class="text-sm font-bold text-slate-900">{{ addr.label }}</span>
                        @if (addr.isDefault) {
                          <span class="rounded-full bg-emerald-100 px-2 py-0.5 text-[10px] font-bold text-emerald-700">
                            DEFAULT
                          </span>
                        }
                      </div>
                      <p class="mt-1 text-xs font-medium text-slate-700">{{ addr.recipientName }}</p>
                      <p class="mt-0.5 text-xs text-slate-500">
                        {{ addr.line1 }}{{ addr.line2 ? ', ' + addr.line2 : '' }}, {{ addr.city }},
                        {{ addr.state }} {{ addr.postalCode }}, {{ addr.country }}
                      </p>
                    </button>
                  }
                </div>
              </section>
            }

            <!-- Shipping Form -->
            <section class="card-surface p-6">
              <h2 class="text-lg font-extrabold text-slate-900">Shipping Destination</h2>
              <form [formGroup]="addressForm" class="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-2">
                <div class="sm:col-span-2">
                  <label class="label-text" for="recipientName">Recipient Name</label>
                  <input id="recipientName" type="text" formControlName="recipientName" class="input-field" />
                </div>

                <div class="sm:col-span-2">
                  <label class="label-text" for="line1">Address Line 1</label>
                  <input id="line1" type="text" formControlName="line1" class="input-field" />
                </div>

                <div class="sm:col-span-2">
                  <label class="label-text" for="line2">Address Line 2 (Optional)</label>
                  <input id="line2" type="text" formControlName="line2" class="input-field" />
                </div>

                <div>
                  <label class="label-text" for="city">City</label>
                  <input id="city" type="text" formControlName="city" class="input-field" />
                </div>

                <div>
                  <label class="label-text" for="state">State / Region</label>
                  <input id="state" type="text" formControlName="state" class="input-field" />
                </div>

                <div>
                  <label class="label-text" for="postalCode">Postal Code</label>
                  <input id="postalCode" type="text" formControlName="postalCode" class="input-field" />
                </div>

                <div>
                  <label class="label-text" for="country">Country</label>
                  <input id="country" type="text" formControlName="country" class="input-field" />
                </div>

                <div class="sm:col-span-2">
                  <label class="label-text" for="phone">Contact Phone (Optional)</label>
                  <input id="phone" type="text" formControlName="phone" class="input-field" />
                </div>
              </form>
            </section>
          </div>

          <!-- Summary + Place Order -->
          <aside class="lg:col-span-4">
            <div class="card-surface sticky top-24 p-6">
              <h2 class="text-lg font-extrabold text-slate-900">Checkout Summary</h2>
              <ul class="mt-4 divide-y divide-slate-100">
                @for (item of s.items; track item.sku) {
                  <li class="flex items-center justify-between gap-3 py-3 text-sm">
                    <div class="min-w-0">
                      <p class="truncate font-semibold text-slate-900">{{ item.productName }}</p>
                      <p class="text-xs text-slate-500">{{ item.sku }} × {{ item.quantity }}</p>
                    </div>
                    <span class="font-bold text-slate-900">
                      {{ item.lineTotalCents | money : item.currency }}
                    </span>
                  </li>
                }
              </ul>

              <div class="mt-4 border-t border-slate-100 pt-4">
                <div class="flex justify-between text-base font-black text-slate-900">
                  <span>Subtotal</span>
                  <span>{{ s.subtotalCents | money : s.currency }}</span>
                </div>
                <p class="mt-2 text-xs text-slate-500">
                  Submitting places an asynchronous order (202 Accepted) and starts Inventory & Payment Saga orchestration.
                </p>
              </div>

              <button
                type="button"
                (click)="placeOrder()"
                [disabled]="!canSubmit()"
                class="btn-primary mt-6 w-full py-3 text-base"
              >
                {{ placing() ? 'Placing Order...' : 'Place Order' }}
              </button>
            </div>
          </aside>
        </div>
      }
    </div>
  `,
})
export class CheckoutPageComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly orderApi = inject(OrderApiService);
  private readonly userApi = inject(UserApiService);
  private readonly cartStore = inject(CartStore);
  private readonly toastStore = inject(ToastStore);
  private readonly router = inject(Router);

  protected readonly loading = signal(true);
  protected readonly placing = signal(false);
  protected readonly summary = signal<CheckoutSummary | null>(null);
  protected readonly selectedAddressId = signal<string | null>(null);
  protected readonly idempotencyKey = signal<string>(generateUuid());

  protected readonly addressForm = this.fb.nonNullable.group({
    recipientName: ['', [Validators.required]],
    line1: ['', [Validators.required]],
    line2: [''],
    city: ['', [Validators.required]],
    state: ['', [Validators.required]],
    postalCode: ['', [Validators.required]],
    country: ['US', [Validators.required]],
    phone: [''],
  });

  protected readonly canSubmit = computed(
    () =>
      !this.loading() &&
      !this.placing() &&
      (this.summary()?.items?.length ?? 0) > 0 &&
      this.addressForm.valid
  );

  ngOnInit(): void {
    this.orderApi
      .getCheckoutSummary()
      .pipe(
        catchError(() =>
          forkJoin({
            cart: this.cartStore.loadCart(true),
            addresses: this.userApi.listMyAddresses().pipe(catchError(() => of([]))),
          }).pipe(
            map(({ cart, addresses }): CheckoutSummary => {
              const items = (cart?.items ?? []).map((item) => ({
                ...item,
                inStock: true,
                availableQty: null,
              }));
              const defaultAddress = addresses.find((a) => a.isDefault) ?? addresses[0] ?? null;
              return {
                items,
                itemCount: cart?.itemCount ?? items.length,
                totalQuantity: cart?.totalQuantity ?? items.reduce((acc, i) => acc + i.quantity, 0),
                subtotalCents: cart?.subtotalCents ?? items.reduce((acc, i) => acc + i.lineTotalCents, 0),
                currency: cart?.currency ?? 'USD',
                addresses,
                defaultAddress,
                addressesAvailable: addresses.length > 0,
                inventoryAvailable: false,
                hasStockWarnings: false,
                stockWarnings: [],
                canCheckout: items.length > 0,
              };
            })
          )
        )
      )
      .subscribe((res) => {
        this.summary.set(res);
        if (res.defaultAddress) {
          this.selectSavedAddress(res.defaultAddress);
        } else if (res.addresses.length > 0) {
          this.selectSavedAddress(res.addresses[0]);
        }
        this.loading.set(false);
      });
  }

  protected selectSavedAddress(address: Address): void {
    this.selectedAddressId.set(address.id);
    this.addressForm.patchValue({
      recipientName: address.recipientName,
      line1: address.line1,
      line2: address.line2 ?? '',
      city: address.city,
      state: address.state || 'NA',
      postalCode: address.postalCode,
      country: address.country,
    });
  }

  protected useCustomAddress(): void {
    this.selectedAddressId.set(null);
    this.addressForm.reset({
      recipientName: '',
      line1: '',
      line2: '',
      city: '',
      state: '',
      postalCode: '',
      country: 'US',
      phone: '',
    });
  }

  protected regenerateKey(): void {
    this.idempotencyKey.set(generateUuid());
  }

  protected placeOrder(): void {
    const currentSummary = this.summary();
    if (!currentSummary || this.addressForm.invalid || this.placing()) {
      this.addressForm.markAllAsTouched();
      return;
    }

    this.placing.set(true);
    const formValue = this.addressForm.getRawValue();
    const shippingAddress: ShippingAddress = {
      recipientName: formValue.recipientName.trim(),
      line1: formValue.line1.trim(),
      line2: formValue.line2.trim() || null,
      city: formValue.city.trim(),
      state: formValue.state.trim(),
      postalCode: formValue.postalCode.trim(),
      country: formValue.country.trim(),
      phone: formValue.phone.trim() || null,
    };

    this.orderApi
      .createOrder(
        {
          items: currentSummary.items.map((item) => ({ sku: item.sku, quantity: item.quantity })),
          shippingAddress,
          currency: currentSummary.currency || 'USD',
        },
        this.idempotencyKey()
      )
      .subscribe({
        next: (order) => {
          this.placing.set(false);
          this.toastStore.success('Order Submitted', `Order ${order.orderNumber} is being processed.`);
          this.cartStore.loadCart(true).subscribe();
          void this.router.navigate(['/orders', order.orderId]);
        },
        error: () => {
          this.placing.set(false);
        },
      });
  }
}
