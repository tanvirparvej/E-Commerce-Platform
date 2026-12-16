import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { PageResponse } from '../../../core/models/api.model';
import { OrderStatus, OrderSummary } from '../../../core/models/cart-order.model';
import { OrderApiService } from '../../../core/services/order-api.service';
import { MoneyPipe } from '../../../core/utils/money.pipe';
import { StatusBadgeComponent } from '../../../shared/components/status-badge.component';

@Component({
  selector: 'app-order-history-page',
  standalone: true,
  imports: [RouterLink, FormsModule, DatePipe, MoneyPipe, StatusBadgeComponent],
  template: `
    <div class="card-surface p-6">
      <div class="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 class="text-xl font-black text-slate-900">Order History</h1>
          <p class="mt-1 text-sm text-slate-500">Track your past orders and their delivery status</p>
        </div>

        <select
          [ngModel]="statusFilter()"
          (ngModelChange)="onStatusChange($event)"
          class="input-field w-auto"
          aria-label="Filter orders by status"
        >
          <option value="">All Statuses</option>
          <option value="PENDING">Pending</option>
          <option value="INVENTORY_RESERVED">Inventory Reserved</option>
          <option value="CONFIRMED">Confirmed</option>
          <option value="SHIPPED">Shipped</option>
          <option value="DELIVERED">Delivered</option>
          <option value="CANCELLED">Cancelled</option>
        </select>
      </div>

      @if (loading()) {
        <div class="mt-6 space-y-3">
          @for (i of [1, 2, 3]; track i) {
            <div class="h-20 animate-pulse rounded-2xl bg-slate-100"></div>
          }
        </div>
      } @else if (ordersPage().items.length === 0) {
        <div class="py-12 text-center">
          <p class="text-sm font-semibold text-slate-700">No orders found</p>
          <a routerLink="/products" class="btn-primary mt-4">Start Shopping</a>
        </div>
      } @else {
        <div class="mt-6 divide-y divide-slate-100">
          @for (order of ordersPage().items; track order.orderId) {
            <div class="flex flex-col gap-3 py-4 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <div class="flex items-center gap-3">
                  <span class="font-mono text-sm font-bold text-slate-900">{{ order.orderNumber }}</span>
                  <app-status-badge [status]="order.status" />
                </div>
                <p class="mt-1 text-xs text-slate-500">
                  {{ order.primaryItemName || 'Order items' }} ({{ order.itemCount }} items) •
                  {{ order.createdAt | date : 'medium' }}
                </p>
              </div>
              <div class="flex items-center gap-4">
                <span class="text-base font-extrabold text-slate-900">
                  {{ order.totalCents | money : 'BDT' }}
                </span>
                <a [routerLink]="['/orders', order.orderId]" class="btn-secondary py-2">
                  Track Order
                </a>
              </div>
            </div>
          }
        </div>

        @if (ordersPage().totalPages > 1) {
          <div class="mt-6 flex items-center justify-end gap-3">
            <button type="button" (click)="loadPage(page() - 1)" [disabled]="page() === 0" class="btn-secondary py-2">
              Prev
            </button>
            <span class="text-xs font-semibold text-slate-600">
              Page {{ page() + 1 }} / {{ ordersPage().totalPages }}
            </span>
            <button
              type="button"
              (click)="loadPage(page() + 1)"
              [disabled]="ordersPage().last"
              class="btn-secondary py-2"
            >
              Next
            </button>
          </div>
        }
      }
    </div>
  `,
})
export class OrderHistoryComponent implements OnInit {
  private readonly orderApi = inject(OrderApiService);

  protected readonly loading = signal(true);
  protected readonly statusFilter = signal<OrderStatus | ''>('');
  protected readonly page = signal(0);
  protected readonly ordersPage = signal<PageResponse<OrderSummary>>({
    items: [],
    page: 0,
    size: 10,
    totalElements: 0,
    totalPages: 0,
    last: true,
  });

  ngOnInit(): void {
    this.loadPage(0);
  }

  protected onStatusChange(status: OrderStatus | ''): void {
    this.statusFilter.set(status);
    this.loadPage(0);
  }

  protected loadPage(nextPage: number): void {
    if (nextPage < 0) {
      return;
    }
    this.page.set(nextPage);
    this.loading.set(true);
    this.orderApi.listMyOrders(this.statusFilter(), nextPage, 10).subscribe({
      next: (res) => {
        this.ordersPage.set(res);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }
}
