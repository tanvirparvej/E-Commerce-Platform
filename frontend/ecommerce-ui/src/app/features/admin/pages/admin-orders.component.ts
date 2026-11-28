import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { catchError, of } from 'rxjs';
import { PageResponse } from '../../../core/models/api.model';
import { OrderStatus, OrderSummary } from '../../../core/models/cart-order.model';
import { ShipmentStatus } from '../../../core/models/user-inventory.model';
import { AdminApiService } from '../../../core/services/admin-api.service';
import { ToastStore } from '../../../core/stores/toast.store';
import { MoneyPipe } from '../../../core/utils/money.pipe';
import { StatusBadgeComponent } from '../../../shared/components/status-badge.component';

@Component({
  selector: 'app-admin-orders',
  standalone: true,
  imports: [ReactiveFormsModule, FormsModule, RouterLink, DatePipe, MoneyPipe, StatusBadgeComponent],
  template: `
    <div class="space-y-6">
      <!-- Orders Dashboard -->
      <section class="card-surface p-6">
        <div class="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h1 class="text-xl font-black text-slate-900">Orders & Shipment Fulfillment</h1>
            <p class="mt-1 text-sm text-slate-500">Monitor Saga orders and advance carrier shipment statuses</p>
          </div>

          <select
            [ngModel]="statusFilter()"
            (ngModelChange)="statusFilter.set($event); loadOrders(0)"
            class="input-field w-auto"
          >
            <option value="">All Statuses</option>
            <option value="PENDING">PENDING</option>
            <option value="INVENTORY_RESERVED">INVENTORY_RESERVED</option>
            <option value="CONFIRMED">CONFIRMED</option>
            <option value="SHIPPED">SHIPPED</option>
            <option value="DELIVERED">DELIVERED</option>
            <option value="CANCELLED">CANCELLED</option>
          </select>
        </div>

        @if (loading()) {
          <div class="mt-6 h-40 animate-pulse rounded-2xl bg-slate-100"></div>
        } @else if (ordersPage().items.length === 0) {
          <p class="mt-6 text-sm text-slate-500">No orders matched this filter.</p>
        } @else {
          <div class="mt-6 overflow-x-auto">
            <table class="min-w-full divide-y divide-slate-200 text-left text-sm">
              <thead class="text-xs font-bold tracking-wider text-slate-500 uppercase">
                <tr>
                  <th class="py-3 pr-4">Order</th>
                  <th class="py-3 pr-4">Status</th>
                  <th class="py-3 pr-4">Total</th>
                  <th class="py-3 pr-4">Created</th>
                  <th class="py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                @for (order of ordersPage().items; track order.orderId) {
                  <tr>
                    <td class="py-3.5 pr-4">
                      <p class="font-mono text-xs font-bold text-slate-900">{{ order.orderNumber }}</p>
                      <p class="text-xs text-slate-500">{{ order.primaryItemName || 'Items: ' + order.itemCount }}</p>
                    </td>
                    <td class="py-3.5 pr-4">
                      <app-status-badge [status]="order.status" />
                    </td>
                    <td class="py-3.5 pr-4 font-bold text-slate-900">
                      {{ order.totalCents | money : 'USD' }}
                    </td>
                    <td class="py-3.5 pr-4 text-xs text-slate-500">
                      {{ order.createdAt | date : 'short' }}
                    </td>
                    <td class="py-3.5 text-right">
                      <div class="inline-flex gap-3 text-xs font-semibold">
                        <a [routerLink]="['/orders', order.orderId]" class="text-indigo-600 hover:text-indigo-700">
                          Details
                        </a>
                        <button
                          type="button"
                          (click)="prefillShipmentForOrder(order.orderId)"
                          class="text-amber-700 hover:text-amber-800"
                        >
                          Update Shipment
                        </button>
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </section>

      <!-- Shipment Status Updater -->
      <section class="card-surface p-6">
        <h2 class="text-lg font-extrabold text-slate-900">Shipment Status Updater</h2>
        <p class="mt-1 text-xs text-slate-500">
          Dispatches <code>PATCH /api/v1/admin/shipments/:id/status</code> to shipping-service
        </p>

        <form [formGroup]="shipmentForm" (ngSubmit)="updateShipment()" class="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label class="label-text" for="shipId">Shipment ID (UUID)</label>
            <input id="shipId" type="text" formControlName="shipmentId" placeholder="Shipment UUID" class="input-field" />
          </div>
          <div>
            <label class="label-text" for="shipStatus">Next Status</label>
            <select id="shipStatus" formControlName="status" class="input-field">
              <option value="LABEL_CREATED">LABEL_CREATED</option>
              <option value="IN_TRANSIT">IN_TRANSIT</option>
              <option value="OUT_FOR_DELIVERY">OUT_FOR_DELIVERY</option>
              <option value="DELIVERED">DELIVERED</option>
            </select>
          </div>
          <div>
            <label class="label-text" for="shipLoc">Location</label>
            <input id="shipLoc" type="text" formControlName="location" placeholder="Chicago Hub, IL" class="input-field" />
          </div>
          <div>
            <label class="label-text" for="shipDesc">Description</label>
            <input id="shipDesc" type="text" formControlName="description" placeholder="Departed sorting facility" class="input-field" />
          </div>
          <div class="sm:col-span-2">
            <button type="submit" [disabled]="shipmentForm.invalid || updating()" class="btn-primary">
              {{ updating() ? 'Updating...' : 'Update Shipment Status' }}
            </button>
          </div>
        </form>
      </section>
    </div>
  `,
})
export class AdminOrdersComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly adminApi = inject(AdminApiService);
  private readonly toastStore = inject(ToastStore);

  protected readonly loading = signal(true);
  protected readonly updating = signal(false);
  protected readonly statusFilter = signal<OrderStatus | ''>('');
  protected readonly ordersPage = signal<PageResponse<OrderSummary>>({
    items: [],
    page: 0,
    size: 20,
    totalElements: 0,
    totalPages: 0,
    last: true,
  });

  protected readonly shipmentForm = this.fb.nonNullable.group({
    shipmentId: ['', [Validators.required]],
    status: ['IN_TRANSIT' as ShipmentStatus, [Validators.required]],
    location: [''],
    description: [''],
  });

  ngOnInit(): void {
    this.loadOrders(0);
  }

  protected loadOrders(page: number): void {
    this.loading.set(true);
    this.adminApi
      .listAdminOrders({ status: this.statusFilter(), page, size: 20 })
      .pipe(catchError(() => of({ items: [], page: 0, size: 20, totalElements: 0, totalPages: 0, last: true })))
      .subscribe((res) => {
        this.ordersPage.set(res);
        this.loading.set(false);
      });
  }

  protected prefillShipmentForOrder(orderId: string): void {
    this.adminApi
      .getShipmentByOrder(orderId)
      .pipe(catchError(() => of(null)))
      .subscribe((shipment) => {
        if (shipment?.id) {
          this.shipmentForm.patchValue({ shipmentId: shipment.id });
          this.toastStore.info('Shipment Loaded', `Loaded shipment ${shipment.trackingNumber}`);
        } else {
          this.toastStore.warning(
            'Shipment Not Found',
            'No shipment record found for this order yet (shipping-service may be offline).'
          );
        }
      });
  }

  protected updateShipment(): void {
    if (this.shipmentForm.invalid || this.updating()) {
      return;
    }
    this.updating.set(true);
    const val = this.shipmentForm.getRawValue();
    this.adminApi
      .updateShipmentStatus(val.shipmentId.trim(), {
        status: val.status,
        location: val.location.trim() || null,
        description: val.description.trim() || null,
      })
      .subscribe({
        next: (updated) => {
          this.updating.set(false);
          this.toastStore.success('Shipment Updated', `Shipment ${updated.trackingNumber} -> ${updated.status}`);
          this.loadOrders(0);
        },
        error: () => this.updating.set(false),
      });
  }
}
