import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthStore } from '../stores/auth.store';
import { ToastStore } from '../stores/toast.store';
import { authInterceptor } from './auth.interceptor';
import { correlationInterceptor } from './correlation.interceptor';
import { errorToastInterceptor } from './error-toast.interceptor';

describe('Core HTTP Interceptors', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  let authStore: AuthStore;
  let toastStore: ToastStore;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(
          withInterceptors([correlationInterceptor, authInterceptor, errorToastInterceptor])
        ),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
    authStore = TestBed.inject(AuthStore);
    toastStore = TestBed.inject(ToastStore);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
    toastStore.clear();
  });

  it('should attach X-Correlation-ID and Authorization headers', () => {
    authStore.setTokens({
      accessToken: 'header.payload.sig',
      refreshToken: 'ref-1',
      tokenType: 'Bearer',
      expiresIn: 900,
    });

    http.get('/api/v1/users/me').subscribe();

    const req = httpMock.expectOne('/api/v1/users/me');
    expect(req.request.headers.get('X-Correlation-ID')).toBeTruthy();
    expect(req.request.headers.get('Authorization')).toBe('Bearer header.payload.sig');
    req.flush({ success: true, data: {} });
  });

  it('should parse RFC 7807 ProblemDetail into a toast on error', () => {
    http.get('/api/v1/orders/missing').subscribe({ error: () => void 0 });

    const req = httpMock.expectOne('/api/v1/orders/missing');
    req.flush(
      {
        title: 'Not Found',
        status: 404,
        detail: 'Order missing was not found',
        errorCode: 'ORDER_NOT_FOUND',
        correlationId: 'corr-1234',
      },
      { status: 404, statusText: 'Not Found' }
    );

    expect(toastStore.toasts().length).toBe(1);
    expect(toastStore.toasts()[0].errorCode).toBe('ORDER_NOT_FOUND');
    expect(toastStore.toasts()[0].message).toContain('Order missing was not found');
  });
});
