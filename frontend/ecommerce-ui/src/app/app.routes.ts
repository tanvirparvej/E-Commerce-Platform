import { Routes } from '@angular/router';
import { adminRoleGuard, authGuard, guestOnlyGuard } from './core/guards/auth.guard';

export const routes: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('./features/storefront/pages/home.component').then((m) => m.StorefrontHomeComponent),
  },
  {
    path: 'products',
    loadComponent: () =>
      import('./features/storefront/pages/product-catalog.component').then(
        (m) => m.ProductCatalogComponent
      ),
  },
  {
    path: 'products/:slug',
    loadComponent: () =>
      import('./features/storefront/pages/product-detail.component').then(
        (m) => m.ProductDetailComponent
      ),
  },
  {
    path: 'auth',
    canActivate: [guestOnlyGuard],
    children: [
      {
        path: 'login',
        loadComponent: () =>
          import('./features/auth/pages/login.component').then((m) => m.LoginComponent),
      },
      {
        path: 'register',
        loadComponent: () =>
          import('./features/auth/pages/register.component').then((m) => m.RegisterComponent),
      },
      { path: '', pathMatch: 'full', redirectTo: 'login' },
    ],
  },
  {
    path: 'cart',
    loadComponent: () =>
      import('./features/cart-checkout/pages/cart-page.component').then((m) => m.CartPageComponent),
  },
  {
    path: 'checkout',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/cart-checkout/pages/checkout-page.component').then(
        (m) => m.CheckoutPageComponent
      ),
  },
  {
    path: 'orders/:id',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/cart-checkout/pages/order-tracking.component').then(
        (m) => m.OrderTrackingComponent
      ),
  },
  {
    path: 'account',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/account/pages/account-layout.component').then(
        (m) => m.AccountLayoutComponent
      ),
    children: [
      {
        path: 'profile',
        loadComponent: () =>
          import('./features/account/pages/profile.component').then((m) => m.ProfileComponent),
      },
      {
        path: 'addresses',
        loadComponent: () =>
          import('./features/account/pages/addresses.component').then((m) => m.AddressesComponent),
      },
      {
        path: 'orders',
        loadComponent: () =>
          import('./features/account/pages/order-history.component').then(
            (m) => m.OrderHistoryComponent
          ),
      },
      {
        path: 'notifications',
        loadComponent: () =>
          import('./features/account/pages/notifications.component').then(
            (m) => m.NotificationsComponent
          ),
      },
      { path: '', pathMatch: 'full', redirectTo: 'profile' },
    ],
  },
  {
    path: 'admin',
    canActivate: [adminRoleGuard],
    loadComponent: () =>
      import('./features/admin/pages/admin-layout.component').then((m) => m.AdminLayoutComponent),
    children: [
      {
        path: 'products',
        loadComponent: () =>
          import('./features/admin/pages/admin-products.component').then(
            (m) => m.AdminProductsComponent
          ),
      },
      {
        path: 'categories',
        loadComponent: () =>
          import('./features/admin/pages/admin-categories.component').then(
            (m) => m.AdminCategoriesComponent
          ),
      },
      {
        path: 'inventory',
        loadComponent: () =>
          import('./features/admin/pages/admin-inventory.component').then(
            (m) => m.AdminInventoryComponent
          ),
      },
      {
        path: 'orders',
        loadComponent: () =>
          import('./features/admin/pages/admin-orders.component').then(
            (m) => m.AdminOrdersComponent
          ),
      },
      { path: '', pathMatch: 'full', redirectTo: 'products' },
    ],
  },
  { path: '**', redirectTo: '' },
];
