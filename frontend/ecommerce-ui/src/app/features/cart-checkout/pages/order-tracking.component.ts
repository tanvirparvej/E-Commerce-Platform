import { DatePipe } from '@angular/common';
import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Subscription, catchError, interval, map, of, switchMap } from 'rxjs';
import { OrderDetailBff } from '../../../core/models/cart-order.model';
import { OrderApiService } from '../../../core/services/order-api.service';
import { ToastStore } from '../../../core/stores/toast.store';
import { MoneyPipe } from '../../../core/utils/money.pipe';
import { StatusBadgeComponent } from '../../../shared/components/status-badge.component';

const HAPPY_STEPS = ['PENDING', 'INVENTORY_RESERVED', 'CONFIRMED', 'SHIPPED', 'DELIVERED'] as const;

@Component({
  selector: 'app-order-tracking',
  standalone: true,
  imports: [RouterLink, DatePipe, MoneyPipe, StatusBadgeComponent],
  template: `
    <div class="mx-auto max-w-6xl px-4 py-8 sm:px-6 lg:px-8">
      <div class="mb-6 flex flex-wrap items-center justify-between gap-4">
        <div>
          <a routerLink="/account/orders" class="text-xs font-semibold text-brand-600 hover:text-brand-700">
            ← Back to Order History
          </a>
          <h1 class="mt-1 text-2xl font-black text-slate-900 sm:text-3xl">
            @if (order(); as o) {
              Order {{ o.orderNumber }}
            } @else {
              Order Tracking
            }
          </h1>
        </div>

        <div class="flex items-center gap-3">
          @if (pollingActive()) {
            <span class="inline-flex items-center gap-2 rounded-full bg-brand-50 px-3 py-1 text-xs font-semibold text-brand-700">
              <span class="h-2 w-2 animate-ping rounded-full bg-brand-600"></span>
              Live Status Updates
            </span>
          }
          <button type="button" (click)="refreshNow()" class="btn-secondary py-2">
            Refresh
          </button>
          @if (isCancellable()) {
            <button
              type="button"
              (click)="cancelOrder()"
              [disabled]="cancelling()"
              class="btn-danger py-2"
            >
              {{ cancelling() ? 'Cancelling...' : 'Cancel Order' }}
            </button>
          }
        </div>
      </div>

      @if (loading()) {
        <div class="space-y-4">
          <div class="h-36 animate-pulse rounded-2xl bg-slate-200"></div>
          <div class="h-64 animate-pulse rounded-2xl bg-slate-200"></div>
        </div>
      } @else if (!order()) {
        <div class="card-surface p-12 text-center">
          <h2 class="text-lg font-bold text-slate-900">Order Not Found</h2>
          <p class="mt-1 text-sm text-slate-500">We could not load this order.</p>
          <a routerLink="/account/orders" class="btn-primary mt-5">My Orders</a>
        </div>
      } @else {
        @let o = order()!;

        <!-- Live Saga Progress -->
        <section class="card-surface mb-6 p-6">
          <div class="flex flex-wrap items-center justify-between gap-4">
            <div class="flex items-center gap-3">
              <app-status-badge [status]="o.status" />
              @if (o.sagaStep) {
                <span class="font-mono text-xs text-slate-500">Progress: {{ o.sagaStep }}</span>
              }
            </div>
            <span class="text-xs text-slate-500">
              Placed {{ o.createdAt | date : 'medium' }}
            </span>
          </div>

          @if (o.status.startsWith('CANCELLED')) {
            <div class="mt-4 rounded-2xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800">
              <p class="font-bold">Order Cancelled ({{ o.status.replace('_', ' ') }})</p>
              @if (o.failureReason) {
                <p class="mt-1 text-xs">{{ o.failureReason }}</p>
              }
            </div>
          } @else {
            <div class="mt-6 grid grid-cols-2 gap-3 sm:grid-cols-5">
              @for (step of happySteps; track step; let idx = $index) {
                <div
                  class="rounded-2xl border p-3 text-center transition"
                  [class]="
                    currentStepIndex() >= idx
                      ? 'border-brand-200 bg-brand-50 text-brand-800'
                      : 'border-slate-200 bg-slate-50 text-slate-400'
                  "
                >
                  <p class="text-[11px] font-bold tracking-wide uppercase">{{ step.replace('_', ' ') }}</p>
                </div>
              }
            </div>
          }
        </section>

        <div class="grid grid-cols-1 gap-6 lg:grid-cols-12">
          <!-- Line Items -->
          <section class="card-surface p-6 lg:col-span-7">
            <h2 class="text-lg font-extrabold text-slate-900">Items</h2>
            <ul class="mt-4 divide-y divide-slate-100">
              @for (item of o.items; track item.sku) {
                <li class="flex items-center justify-between py-3 text-sm">
                  <div>
                    <p class="font-bold text-slate-900">{{ item.productName }}</p>
                    <p class="font-mono text-xs text-slate-500">
                      {{ item.sku }} • {{ item.quantity }} × {{ item.unitPriceCents | money : o.currency }}
                    </p>
                  </div>
                  <span class="font-bold text-slate-900">{{ item.lineTotalCents | money : o.currency }}</span>
                </li>
              }
            </ul>

            <dl class="mt-5 space-y-2 border-t border-slate-100 pt-4 text-sm">
              <div class="flex justify-between text-slate-600">
                <dt>Subtotal</dt>
                <dd>{{ o.subtotalCents | money : o.currency }}</dd>
              </div>
              <div class="flex justify-between text-slate-600">
                <dt>Tax</dt>
                <dd>{{ o.taxCents | money : o.currency }}</dd>
              </div>
              <div class="flex justify-between text-slate-600">
                <dt>Shipping</dt>
                <dd>{{ o.shippingCents | money : o.currency }}</dd>
              </div>
              <div class="flex justify-between border-t border-slate-100 pt-2 text-base font-black text-slate-900">
                <dt>Total</dt>
                <dd>{{ o.totalCents | money : o.currency }}</dd>
              </div>
            </dl>
          </section>

          <!-- Shipping + Payment + Shipment -->
          <div class="space-y-6 lg:col-span-5">
            <section class="card-surface p-6">
              <h2 class="text-sm font-bold tracking-wider text-slate-500 uppercase">Shipping Address</h2>
              <p class="mt-2 text-sm font-bold text-slate-900">{{ o.shippingAddress.recipientName }}</p>
              <p class="mt-1 text-xs text-slate-600">
                {{ o.shippingAddress.line1 }}
                @if (o.shippingAddress.line2) {
                  <span>, {{ o.shippingAddress.line2 }}</span>
                }
              </p>
              <p class="text-xs text-slate-600">
                {{ o.shippingAddress.city }}, {{ o.shippingAddress.state }} {{ o.shippingAddress.postalCode }}
              </p>
              <p class="text-xs text-slate-600">{{ o.shippingAddress.country }}</p>
            </section>

            <section class="card-surface p-6">
              <h2 class="text-sm font-bold tracking-wider text-slate-500 uppercase">Payment</h2>
              @if (o.payment; as pay) {
                <div class="mt-3 space-y-1.5 text-sm">
                  <div class="flex items-center justify-between">
                    <span class="text-slate-600">Status</span>
                    <app-status-badge [status]="pay.status" />
                  </div>
                  <div class="flex justify-between text-xs text-slate-600">
                    <span>Provider</span>
                    <span class="font-semibold text-slate-900">{{ pay.provider }}</span>
                  </div>
                  @if (pay.providerTxId) {
                    <div class="flex justify-between text-xs text-slate-600">
                      <span>Transaction</span>
                      <span class="font-mono text-slate-800">{{ pay.providerTxId }}</span>
                    </div>
                  }
                </div>
              } @else {
                <p class="mt-2 text-xs text-slate-500">
                  {{ o.paymentAvailable ? 'Awaiting payment authorization...' : 'Payment status pending service integration.' }}
                </p>
              }
            </section>

            <section class="card-surface p-6">
              <h2 class="text-sm font-bold tracking-wider text-slate-500 uppercase">Shipment & Tracking</h2>
              @if (o.shipment; as ship) {
                <div class="mt-3 space-y-2 text-xs">
                  <div class="flex items-center justify-between">
                    <span class="text-slate-600">Carrier: <strong>{{ ship.carrier }}</strong></span>
                    <app-status-badge [status]="ship.status" />
                  </div>
                  <p class="font-mono text-slate-700">Tracking #: {{ ship.trackingNumber }}</p>
                  @if (ship.events.length > 0) {
                    <ul class="mt-3 space-y-2 border-l-2 border-brand-200 pl-3">
                      @for (evt of ship.events; track evt.occurredAt) {
                        <li>
                          <p class="font-bold text-slate-800">{{ evt.status }}</p>
                          <p class="text-slate-500">{{ evt.description || evt.location }}</p>
                          <p class="text-[11px] text-slate-400">{{ evt.occurredAt | date : 'short' }}</p>
                        </li>
                      }
                    </ul>
                  }
                </div>
              } @else {
                <p class="mt-2 text-xs text-slate-500">
                  {{ o.trackingNumber ? 'Tracking #: ' + o.trackingNumber : 'Shipment will appear once the order is confirmed.' }}
                </p>
              }
            </section>
          </div>
        </div>
      }
    </div>
  `,
})
export class OrderTrackingComponent implements OnInit, OnDestroy {
  private readonly route = inject(ActivatedRoute);
  private readonly orderApi = inject(OrderApiService);
  private readonly toastStore = inject(ToastStore);

  protected readonly happySteps = HAPPY_STEPS;
  protected readonly loading = signal(true);
  protected readonly cancelling = signal(false);
  protected readonly order = signal<OrderDetailBff | null>(null);
  private orderId = '';
  private pollSub?: Subscription;

  protected readonly pollingActive = computed(() => {
    const status = this.order()?.status;
    return status === 'PENDING' || status === 'INVENTORY_RESERVED';
  });

  protected readonly isCancellable = computed(() => {
    const status = this.order()?.status;
    return status === 'PENDING' || status === 'INVENTORY_RESERVED' || status === 'CONFIRMED';
  });

  protected readonly currentStepIndex = computed(() => {
    const status = this.order()?.status;
    return HAPPY_STEPS.indexOf((status as (typeof HAPPY_STEPS)[number]) ?? 'PENDING');
  });

  ngOnInit(): void {
    this.route.paramMap.subscribe((params) => {
      this.orderId = params.get('id') ?? '';
      this.fetchOrder(true);
      this.startPolling();
    });
  }

  ngOnDestroy(): void {
    this.pollSub?.unsubscribe();
  }

  protected refreshNow(): void {
    this.fetchOrder(false);
  }

  protected cancelOrder(): void {
    if (!this.orderId || this.cancelling()) {
      return;
    }
    this.cancelling.set(true);
    this.orderApi.cancelOrder(this.orderId, 'Cancelled by customer from tracking page').subscribe({
      next: () => {
        this.cancelling.set(false);
        this.toastStore.info('Order Cancelled', 'Cancellation requested. Any payment will be refunded automatically.');
        this.fetchOrder(false);
      },
      error: () => {
        this.cancelling.set(false);
      },
    });
  }

  private startPolling(): void {
    this.pollSub?.unsubscribe();
    this.pollSub = interval(4000).subscribe(() => {
      if (this.pollingActive()) {
        this.fetchOrder(false);
      }
    });
  }

  private fetchOrder(initialLoad: boolean): void {
    if (!this.orderId) {
      this.loading.set(false);
      return;
    }
    if (initialLoad) {
      this.loading.set(true);
    }

    this.orderApi
      .getOrderDetailBff(this.orderId, true)
      .pipe(
        catchError(() =>
          this.orderApi.getOrderDetailDirect(this.orderId).pipe(
            map(
              (detail): OrderDetailBff => ({
                ...detail,
                payment: null,
                paymentAvailable: false,
                shipment: null,
                shippingAvailable: false,
              })
            ),
            catchError(() => of(null))
          )
        )
      )
      .subscribe((detail) => {
        this.order.set(detail);
        this.loading.set(false);
      });
  }
}
