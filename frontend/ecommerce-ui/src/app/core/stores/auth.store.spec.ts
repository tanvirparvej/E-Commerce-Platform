import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthStore } from './auth.store';

function createFakeJwt(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const body = btoa(JSON.stringify(payload));
  return `${header}.${body}.signature`;
}

describe('AuthStore', () => {
  let store: AuthStore;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    store = TestBed.inject(AuthStore);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('should decode JWT claims and detect ROLE_ADMIN', () => {
    const token = createFakeJwt({
      sub: 'user-123',
      email: 'admin@novacart.dev',
      roles: ['ROLE_ADMIN', 'ROLE_CUSTOMER'],
      exp: Math.floor(Date.now() / 1000) + 900,
    });

    store.login({ email: 'admin@novacart.dev', password: 'secret' }).subscribe();

    const req = httpMock.expectOne('/api/v1/auth/login');
    expect(req.request.method).toBe('POST');
    req.flush({
      success: true,
      data: {
        accessToken: token,
        refreshToken: 'refresh-abc',
        tokenType: 'Bearer',
        expiresIn: 900,
      },
      timestamp: new Date().toISOString(),
    });

    expect(store.isAuthenticated()).toBe(true);
    expect(store.isAdminOrSeller()).toBe(true);
    expect(store.user()?.email).toBe('admin@novacart.dev');
  });

  it('should clear tokens on logout', () => {
    const token = createFakeJwt({
      sub: 'user-123',
      email: 'user@novacart.dev',
      roles: ['ROLE_CUSTOMER'],
      exp: Math.floor(Date.now() / 1000) + 900,
    });
    store.setTokens({
      accessToken: token,
      refreshToken: 'refresh-xyz',
      tokenType: 'Bearer',
      expiresIn: 900,
    });

    store.logout(false).subscribe();
    const req = httpMock.expectOne('/api/v1/auth/logout');
    req.flush({ success: true, data: null, timestamp: new Date().toISOString() });

    expect(store.isAuthenticated()).toBe(false);
    expect(store.accessToken()).toBeNull();
  });
});
