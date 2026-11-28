import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { CartStore } from './cart.store';
import { GuestTokenService } from './guest-token.service';

describe('CartStore', () => {
  let cartStore: CartStore;
  let guestTokenService: GuestTokenService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    cartStore = TestBed.inject(CartStore);
    guestTokenService = TestBed.inject(GuestTokenService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('should generate X-Guest-Token when adding item as guest', () => {
    cartStore.addItem('SKU-001', 2, false).subscribe();

    const req = httpMock.expectOne('/api/v1/cart/items');
    expect(req.request.method).toBe('POST');
    expect(req.request.headers.get('X-Guest-Token')).toBeTruthy();
    req.flush({
      success: true,
      data: {
        ownerId: 'guest-1',
        ownerType: 'GUEST',
        items: [
          {
            sku: 'SKU-001',
            productId: 'p1',
            productName: 'Headphones',
            unitPriceCents: 9900,
            currency: 'USD',
            quantity: 2,
            lineTotalCents: 19800,
          },
        ],
        itemCount: 1,
        totalQuantity: 2,
        subtotalCents: 19800,
        currency: 'USD',
        updatedAt: new Date().toISOString(),
      },
      timestamp: new Date().toISOString(),
    });

    expect(cartStore.totalQuantity()).toBe(2);
    expect(cartStore.subtotalCents()).toBe(19800);
  });

  it('should call /api/v1/cart/merge when guest token exists on login', () => {
    const guestToken = guestTokenService.getOrCreateToken();
    cartStore.mergeGuestCartOnLogin().subscribe();

    const req = httpMock.expectOne('/api/v1/cart/merge');
    expect(req.request.method).toBe('POST');
    expect(req.request.headers.get('X-Guest-Token')).toBe(guestToken);
    req.flush({
      success: true,
      data: {
        ownerId: 'user-1',
        ownerType: 'USER',
        items: [],
        itemCount: 0,
        totalQuantity: 0,
        subtotalCents: 0,
        currency: 'USD',
        updatedAt: new Date().toISOString(),
      },
      timestamp: new Date().toISOString(),
    });

    expect(guestTokenService.token()).toBeNull();
  });
});
