import { HttpClient, HttpContext, HttpHeaders, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { SKIP_ERROR_TOAST } from '../interceptors/http-context';
import { ApiResponse, PageResponse } from '../models/api.model';
import {
  CategoryNode,
  ProductCard,
  ProductDetail,
  ProductDetailBff,
  StorefrontHome,
} from '../models/catalog.model';

export interface ProductSearchParams {
  q?: string;
  category?: string;
  brand?: string;
  minPrice?: number | null;
  maxPrice?: number | null;
  sort?: string;
  page?: number;
  size?: number;
}

@Injectable({ providedIn: 'root' })
export class CatalogApiService {
  private readonly http = inject(HttpClient);

  getHome(featuredSize = 12, guestToken?: string | null): Observable<StorefrontHome> {
    const headers = guestToken ? new HttpHeaders({ 'X-Guest-Token': guestToken }) : new HttpHeaders();
    const params = new HttpParams().set('featuredSize', featuredSize);
    return this.http
      .get<ApiResponse<StorefrontHome>>('/api/v1/bff/storefront/home', {
        headers,
        params,
        context: new HttpContext().set(SKIP_ERROR_TOAST, true),
      })
      .pipe(map((res) => res.data));
  }

  searchProducts(query: ProductSearchParams): Observable<PageResponse<ProductCard>> {
    let params = new HttpParams()
      .set('page', String(query.page ?? 0))
      .set('size', String(query.size ?? 12));

    if (query.q?.trim()) {
      params = params.set('q', query.q.trim());
    }
    if (query.category?.trim()) {
      params = params.set('category', query.category.trim());
    }
    if (query.brand?.trim()) {
      params = params.set('brand', query.brand.trim());
    }
    if (query.minPrice != null && query.minPrice >= 0) {
      params = params.set('minPrice', String(query.minPrice));
    }
    if (query.maxPrice != null && query.maxPrice >= 0) {
      params = params.set('maxPrice', String(query.maxPrice));
    }
    if (query.sort?.trim()) {
      params = params.set('sort', query.sort.trim());
    }

    return this.http
      .get<ApiResponse<PageResponse<ProductCard>>>('/api/v1/catalog/products', { params })
      .pipe(map((res) => res.data));
  }

  getProductDetailBff(slug: string): Observable<ProductDetailBff> {
    return this.http
      .get<ApiResponse<ProductDetailBff>>(
        `/api/v1/bff/storefront/products/${encodeURIComponent(slug)}`,
        { context: new HttpContext().set(SKIP_ERROR_TOAST, true) }
      )
      .pipe(map((res) => res.data));
  }

  getProductDetailCatalog(slug: string): Observable<ProductDetail> {
    return this.http
      .get<ApiResponse<ProductDetail>>(`/api/v1/catalog/products/${encodeURIComponent(slug)}`)
      .pipe(map((res) => res.data));
  }

  getCategoryTree(): Observable<CategoryNode[]> {
    return this.http
      .get<ApiResponse<CategoryNode[]>>('/api/v1/catalog/categories/tree')
      .pipe(map((res) => res.data));
  }
}
