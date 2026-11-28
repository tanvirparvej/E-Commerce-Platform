import { HttpClient, HttpContext, HttpHeaders, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { SKIP_ERROR_TOAST } from '../interceptors/http-context';
import { ApiResponse, PageResponse } from '../models/api.model';
import {
  CheckoutSummary,
  CreateOrderRequest,
  OrderDetail,
  OrderDetailBff,
  OrderResponse,
  OrderStatus,
  OrderSummary,
} from '../models/cart-order.model';

@Injectable({ providedIn: 'root' })
export class OrderApiService {
  private readonly http = inject(HttpClient);

  getCheckoutSummary(): Observable<CheckoutSummary> {
    return this.http
      .get<ApiResponse<CheckoutSummary>>('/api/v1/bff/storefront/checkout-summary', {
        context: new HttpContext().set(SKIP_ERROR_TOAST, true),
      })
      .pipe(map((res) => res.data));
  }

  createOrder(payload: CreateOrderRequest, idempotencyKey: string): Observable<OrderResponse> {
    const headers = new HttpHeaders({ 'Idempotency-Key': idempotencyKey });
    return this.http
      .post<ApiResponse<OrderResponse>>('/api/v1/orders', payload, { headers })
      .pipe(map((res) => res.data));
  }

  listMyOrders(status?: OrderStatus | '', page = 0, size = 10): Observable<PageResponse<OrderSummary>> {
    let params = new HttpParams().set('page', String(page)).set('size', String(size));
    if (status) {
      params = params.set('status', status);
    }
    return this.http
      .get<ApiResponse<PageResponse<OrderSummary>>>('/api/v1/orders', { params })
      .pipe(map((res) => res.data));
  }

  getOrderDetailBff(orderId: string, silent = false): Observable<OrderDetailBff> {
    const context = silent ? new HttpContext().set(SKIP_ERROR_TOAST, true) : new HttpContext();
    return this.http
      .get<ApiResponse<OrderDetailBff>>(`/api/v1/bff/storefront/orders/${encodeURIComponent(orderId)}`, {
        context,
      })
      .pipe(map((res) => res.data));
  }

  getOrderDetailDirect(orderId: string): Observable<OrderDetail> {
    return this.http
      .get<ApiResponse<OrderDetail>>(`/api/v1/orders/${encodeURIComponent(orderId)}`)
      .pipe(map((res) => res.data));
  }

  cancelOrder(orderId: string, reason?: string): Observable<OrderResponse> {
    return this.http
      .post<ApiResponse<OrderResponse>>(
        `/api/v1/orders/${encodeURIComponent(orderId)}/cancel`,
        reason ? { reason } : {}
      )
      .pipe(map((res) => res.data));
  }
}
