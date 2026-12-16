import { HttpContext, HttpHeaders } from '@angular/common/http';
import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, catchError, finalize, map, of, tap } from 'rxjs';
import { SKIP_ERROR_TOAST } from '../interceptors/http-context';
import { ApiResponse } from '../models/api.model';
import { CartResponse } from '../models/cart-order.model';
import { AuthStore } from './auth.store';
import { GuestTokenService } from './guest-token.service';
import { ToastStore } from './toast.store';

@Injectable({ providedIn: 'root' })
export class CartStore {
  private readonly http = inject(HttpClient);
  private readonly authStore = inject(AuthStore);
  private readonly guestTokenService = inject(GuestTokenService);
  private readonly toastStore = inject(ToastStore);

  private readonly _cart = signal<CartResponse | null>(null);
  private readonly _loading = signal(false);
  private readonly _drawerOpen = signal(false);

  readonly cart = this._cart.asReadonly();
  readonly loading = this._loading.asReadonly();
  readonly drawerOpen = this._drawerOpen.asReadonly();
  readonly guestToken = this.guestTokenService.token;

  readonly items = computed(() => this._cart()?.items ?? []);
  readonly itemCount = computed(() => this._cart()?.itemCount ?? 0);
  readonly totalQuantity = computed(() => this._cart()?.totalQuantity ?? 0);
  readonly subtotalCents = computed(() => this._cart()?.subtotalCents ?? 0);
  readonly currency = computed(() => this._cart()?.currency ?? 'BDT');

  openDrawer(): void {
    this._drawerOpen.set(true);
  }

  closeDrawer(): void {
    this._drawerOpen.set(false);
  }

  loadCart(silent = true): Observable<CartResponse | null> {
    if (!this.authStore.isAuthenticated() && !this.guestTokenService.token()) {
      this._cart.set(null);
      return of(null);
    }

    this._loading.set(true);
    const context = silent ? new HttpContext().set(SKIP_ERROR_TOAST, true) : new HttpContext();

    return this.http
      .get<ApiResponse<CartResponse>>('/api/v1/cart', {
        headers: this.buildGuestHeaders(false),
        context,
      })
      .pipe(
        map((res) => res.data),
        tap((cart) => this._cart.set(cart)),
        catchError(() => of(null)),
        finalize(() => this._loading.set(false))
      );
  }

  addItem(sku: string, quantity = 1, openDrawerAfter = true): Observable<CartResponse> {
    this._loading.set(true);
    return this.http
      .post<ApiResponse<CartResponse>>(
        '/api/v1/cart/items',
        { sku, quantity },
        { headers: this.buildGuestHeaders(true) }
      )
      .pipe(
        map((res) => res.data),
        tap((cart) => {
          this._cart.set(cart);
          this.toastStore.success('Added to Cart', `${quantity} × ${sku} added to your cart.`);
          if (openDrawerAfter) {
            this._drawerOpen.set(true);
          }
        }),
        finalize(() => this._loading.set(false))
      );
  }

  updateItem(sku: string, quantity: number): Observable<CartResponse> {
    if (quantity <= 0) {
      return this.removeItem(sku);
    }
    this._loading.set(true);
    return this.http
      .put<ApiResponse<CartResponse>>(
        `/api/v1/cart/items/${encodeURIComponent(sku)}`,
        { quantity },
        { headers: this.buildGuestHeaders(true) }
      )
      .pipe(
        map((res) => res.data),
        tap((cart) => this._cart.set(cart)),
        finalize(() => this._loading.set(false))
      );
  }

  removeItem(sku: string): Observable<CartResponse> {
    this._loading.set(true);
    return this.http
      .delete<ApiResponse<CartResponse>>(`/api/v1/cart/items/${encodeURIComponent(sku)}`, {
        headers: this.buildGuestHeaders(true),
      })
      .pipe(
        map((res) => res.data),
        tap((cart) => this._cart.set(cart)),
        finalize(() => this._loading.set(false))
      );
  }

  clearCart(): Observable<CartResponse> {
    this._loading.set(true);
    return this.http
      .delete<ApiResponse<CartResponse>>('/api/v1/cart', {
        headers: this.buildGuestHeaders(true),
      })
      .pipe(
        map((res) => res.data),
        tap((cart) => this._cart.set(cart)),
        finalize(() => this._loading.set(false))
      );
  }

  /**
   * Automatically merges an anonymous guest cart into the authenticated user's cart on login/register.
   */
  mergeGuestCartOnLogin(): Observable<CartResponse | null> {
    const guestToken = this.guestTokenService.token();
    if (!guestToken) {
      return this.loadCart(true);
    }

    this._loading.set(true);
    return this.http
      .post<ApiResponse<CartResponse>>(
        '/api/v1/cart/merge',
        {},
        {
          headers: new HttpHeaders({ 'X-Guest-Token': guestToken }),
          context: new HttpContext().set(SKIP_ERROR_TOAST, true),
        }
      )
      .pipe(
        map((res) => res.data),
        tap((cart) => {
          this._cart.set(cart);
          this.guestTokenService.clearToken();
          if (cart.totalQuantity > 0) {
            this.toastStore.info('Cart Synced', 'Your guest cart items were merged into your account.');
          }
        }),
        catchError(() => {
          this.guestTokenService.clearToken();
          return this.loadCart(true);
        }),
        finalize(() => this._loading.set(false))
      );
  }

  resetLocalState(): void {
    this._cart.set(null);
    this._drawerOpen.set(false);
  }

  private buildGuestHeaders(createIfAuthenticatedAbsent: boolean): HttpHeaders {
    if (this.authStore.isAuthenticated()) {
      return new HttpHeaders();
    }
    const token = createIfAuthenticatedAbsent
      ? this.guestTokenService.getOrCreateToken()
      : this.guestTokenService.token();
    return token ? new HttpHeaders({ 'X-Guest-Token': token }) : new HttpHeaders();
  }
}
