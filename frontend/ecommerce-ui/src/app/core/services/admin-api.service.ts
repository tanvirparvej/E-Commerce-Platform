import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { SKIP_ERROR_TOAST } from '../interceptors/http-context';
import { ApiResponse, PageResponse } from '../models/api.model';
import { OrderStatus, OrderSummary, ShipmentSummary } from '../models/cart-order.model';
import {
  CreateCategoryRequest,
  CreateProductRequest,
  CreateVariantRequest,
  ProductWriteResponse,
  UpdateCategoryRequest,
  UpdateProductRequest,
  UpdateVariantRequest,
  VariantWriteResponse,
} from '../models/catalog.model';
import {
  AdjustInventoryRequest,
  InventoryAdjustmentResponse,
  InventoryAvailability,
  UpdateShipmentStatusRequest,
} from '../models/user-inventory.model';

export interface CategoryWriteResponse {
  id: string;
  name: string;
  slug: string;
  path: string;
  sortOrder: number;
  active: boolean;
}

@Injectable({ providedIn: 'root' })
export class AdminApiService {
  private readonly http = inject(HttpClient);

  createCategory(payload: CreateCategoryRequest): Observable<CategoryWriteResponse> {
    return this.http
      .post<ApiResponse<CategoryWriteResponse>>('/api/v1/admin/categories', payload)
      .pipe(map((res) => res.data));
  }

  updateCategory(categoryId: string, payload: UpdateCategoryRequest): Observable<CategoryWriteResponse> {
    return this.http
      .put<ApiResponse<CategoryWriteResponse>>(
        `/api/v1/admin/categories/${encodeURIComponent(categoryId)}`,
        payload
      )
      .pipe(map((res) => res.data));
  }

  deleteCategory(categoryId: string): Observable<void> {
    return this.http
      .delete<ApiResponse<void>>(`/api/v1/admin/categories/${encodeURIComponent(categoryId)}`)
      .pipe(map(() => void 0));
  }

  createProduct(payload: CreateProductRequest): Observable<ProductWriteResponse> {
    return this.http
      .post<ApiResponse<ProductWriteResponse>>('/api/v1/admin/products', payload)
      .pipe(map((res) => res.data));
  }

  updateProduct(productId: string, payload: UpdateProductRequest): Observable<ProductWriteResponse> {
    return this.http
      .put<ApiResponse<ProductWriteResponse>>(
        `/api/v1/admin/products/${encodeURIComponent(productId)}`,
        payload
      )
      .pipe(map((res) => res.data));
  }

  deleteProduct(productId: string): Observable<void> {
    return this.http
      .delete<ApiResponse<void>>(`/api/v1/admin/products/${encodeURIComponent(productId)}`)
      .pipe(map(() => void 0));
  }

  addVariant(productId: string, payload: CreateVariantRequest): Observable<VariantWriteResponse> {
    return this.http
      .post<ApiResponse<VariantWriteResponse>>(
        `/api/v1/admin/products/${encodeURIComponent(productId)}/variants`,
        payload
      )
      .pipe(map((res) => res.data));
  }

  updateVariant(
    productId: string,
    variantId: string,
    payload: UpdateVariantRequest
  ): Observable<VariantWriteResponse> {
    return this.http
      .put<ApiResponse<VariantWriteResponse>>(
        `/api/v1/admin/products/${encodeURIComponent(productId)}/variants/${encodeURIComponent(variantId)}`,
        payload
      )
      .pipe(map((res) => res.data));
  }

  getSkuAvailability(sku: string): Observable<InventoryAvailability> {
    return this.http
      .get<ApiResponse<InventoryAvailability>>(`/api/v1/inventory/skus/${encodeURIComponent(sku)}`)
      .pipe(map((res) => res.data));
  }

  getBatchSkuAvailability(skus: string[]): Observable<InventoryAvailability[]> {
    return this.http
      .post<ApiResponse<InventoryAvailability[]>>('/api/v1/inventory/skus/batch', { skus })
      .pipe(map((res) => res.data));
  }

  adjustInventory(payload: AdjustInventoryRequest): Observable<InventoryAdjustmentResponse> {
    return this.http
      .post<ApiResponse<InventoryAdjustmentResponse>>('/api/v1/admin/inventory/adjust', payload)
      .pipe(map((res) => res.data));
  }

  listAdminOrders(query: {
    status?: OrderStatus | '';
    from?: string;
    to?: string;
    page?: number;
    size?: number;
  }): Observable<PageResponse<OrderSummary>> {
    let params = new HttpParams()
      .set('page', String(query.page ?? 0))
      .set('size', String(query.size ?? 20));
    if (query.status) {
      params = params.set('status', query.status);
    }
    if (query.from) {
      params = params.set('from', query.from);
    }
    if (query.to) {
      params = params.set('to', query.to);
    }
    return this.http
      .get<ApiResponse<PageResponse<OrderSummary>>>('/api/v1/admin/orders', { params })
      .pipe(map((res) => res.data));
  }

  getShipmentByOrder(orderId: string): Observable<ShipmentSummary> {
    return this.http
      .get<ApiResponse<ShipmentSummary>>(`/api/v1/shipments/orders/${encodeURIComponent(orderId)}`, {
        context: new HttpContext().set(SKIP_ERROR_TOAST, true),
      })
      .pipe(map((res) => res.data));
  }

  updateShipmentStatus(
    shipmentId: string,
    payload: UpdateShipmentStatusRequest
  ): Observable<ShipmentSummary> {
    return this.http
      .patch<ApiResponse<ShipmentSummary>>(
        `/api/v1/admin/shipments/${encodeURIComponent(shipmentId)}/status`,
        payload
      )
      .pipe(map((res) => res.data));
  }
}
