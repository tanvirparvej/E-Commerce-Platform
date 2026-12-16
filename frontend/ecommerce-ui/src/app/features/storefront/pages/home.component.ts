import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, map, of } from 'rxjs';
import { CategoryNode, ProductCard } from '../../../core/models/catalog.model';
import { CatalogApiService } from '../../../core/services/catalog-api.service';
import { GuestTokenService } from '../../../core/stores/guest-token.service';
import { ProductCardComponent } from '../components/product-card.component';

@Component({
  selector: 'app-storefront-home',
  standalone: true,
  imports: [RouterLink, ProductCardComponent],
  template: `
    <div class="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
      <!-- Hero Banner -->
      <section class="relative overflow-hidden rounded-3xl bg-gradient-to-br from-brand-950 via-brand-900 to-brand-800 px-8 py-14 text-white shadow-xl sm:px-12 lg:py-20">
        <div class="relative z-10 max-w-2xl">
          <span class="inline-flex items-center gap-2 rounded-full border border-gold-400/40 bg-white/10 px-3 py-1 text-[10px] font-semibold tracking-[0.22em] text-gold-300 uppercase backdrop-blur-xs">
            Toma's Collection · Bangladesh
          </span>
          <h1 class="mt-5 font-display text-4xl leading-tight font-bold tracking-tight sm:text-6xl">
            Timeless Elegance,<br />
            <span class="text-gold-300 italic">Woven for You</span>
          </h1>
          <p class="mt-5 max-w-xl text-sm leading-relaxed text-brand-100 sm:text-base">
            Sarees, salwar kameez, kurtis, hijabs and more — handpicked for the modern
            Bangladeshi woman. Quality you can feel, prices you can trust.
          </p>
          <div class="mt-8 flex flex-wrap gap-3">
            <a routerLink="/products" class="btn-primary bg-gold-500 px-6 py-3 text-sm text-brand-950 hover:bg-gold-400">
              Shop New Arrivals
            </a>
            <a routerLink="/account/orders" class="btn-secondary border-white/25 bg-white/10 px-6 py-3 text-white hover:bg-white/20">
              Track My Order
            </a>
          </div>
          <div class="mt-8 flex flex-wrap gap-x-6 gap-y-2 text-[11px] font-medium text-brand-100">
            <span>✓ Cash on Delivery</span>
            <span>✓ Easy 7-day Exchange</span>
            <span>✓ Authentic Quality</span>
          </div>
        </div>
        <div class="pointer-events-none absolute -top-24 -right-24 h-80 w-80 rounded-full bg-gold-400/20 blur-3xl"></div>
        <div class="pointer-events-none absolute -bottom-24 right-24 h-64 w-64 rounded-full bg-brand-400/25 blur-3xl"></div>
      </section>

      <!-- Promo Banners -->
      <section class="mt-6 grid grid-cols-1 gap-4 sm:grid-cols-3">
        <a routerLink="/products" class="group overflow-hidden rounded-2xl bg-gradient-to-r from-brand-100 to-brand-50 p-5 transition hover:shadow-md">
          <p class="text-[10px] font-bold tracking-[0.2em] text-brand-600 uppercase">Eid Collection</p>
          <p class="mt-1 font-display text-lg font-bold text-brand-900">Festive Sarees &amp; Salwar</p>
          <p class="mt-1 text-xs text-brand-700/80">Elegant picks for the celebration →</p>
        </a>
        <a routerLink="/products" class="group overflow-hidden rounded-2xl bg-gradient-to-r from-amber-50 to-orange-50 p-5 transition hover:shadow-md">
          <p class="text-[10px] font-bold tracking-[0.2em] text-amber-700 uppercase">New In</p>
          <p class="mt-1 font-display text-lg font-bold text-slate-900">Kurtis &amp; Casual Wear</p>
          <p class="mt-1 text-xs text-slate-600">Fresh everyday styles →</p>
        </a>
        <a routerLink="/products" class="group overflow-hidden rounded-2xl bg-gradient-to-r from-emerald-50 to-teal-50 p-5 transition hover:shadow-md">
          <p class="text-[10px] font-bold tracking-[0.2em] text-emerald-700 uppercase">Delivery</p>
          <p class="mt-1 font-display text-lg font-bold text-slate-900">Free in Dhaka</p>
          <p class="mt-1 text-xs text-slate-600">On orders over ৳2,000 · COD available →</p>
        </a>
      </section>

      <!-- Categories Strip -->
      <section class="mt-10">
        <div class="flex items-center justify-between">
          <h2 class="font-display text-2xl font-bold text-slate-900">Shop by Category</h2>
          <a routerLink="/products" class="text-sm font-semibold text-brand-600 hover:text-brand-700">
            All Categories →
          </a>
        </div>

        @if (loading()) {
          <div class="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-4 lg:grid-cols-6">
            @for (item of [1, 2, 3, 4, 5, 6]; track item) {
              <div class="h-20 animate-pulse rounded-2xl bg-slate-200"></div>
            }
          </div>
        } @else if (categories().length === 0) {
          <div class="card-surface mt-4 p-6 text-sm text-slate-500">
            No categories available yet. Administrators can create categories in the Admin Portal.
          </div>
        } @else {
          <div class="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6">
            @for (cat of categories(); track cat.id) {
              <a
                [routerLink]="['/products']"
                [queryParams]="{ category: cat.slug }"
                class="card-surface flex flex-col justify-between p-4 transition hover:border-brand-300 hover:bg-brand-50/40"
              >
                <span class="text-sm font-bold text-slate-900">{{ cat.name }}</span>
                <span class="mt-2 text-xs text-slate-500">{{ cat.children.length }} subcategories</span>
              </a>
            }
          </div>
        }
      </section>

      <!-- Featured Products -->
      <section class="mt-12">
        <div class="flex items-center justify-between">
          <div>
            <h2 class="font-display text-2xl font-bold text-slate-900">New Arrivals</h2>
            <p class="mt-0.5 text-xs text-slate-500">Fresh pieces added to the Astha collection</p>
          </div>
          <a routerLink="/products" class="text-sm font-semibold text-brand-600 hover:text-brand-700">
            View All →
          </a>
        </div>

        @if (loading()) {
          <div class="mt-5 grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-4">
            @for (item of [1, 2, 3, 4]; track item) {
              <div class="h-72 animate-pulse rounded-2xl bg-slate-200"></div>
            }
          </div>
        } @else if (featuredProducts().length === 0) {
          <div class="card-surface mt-5 p-10 text-center">
            <p class="text-base font-semibold text-slate-800">No featured products found</p>
            <p class="mt-1 text-xs text-slate-500">
              Start the backend services or create sample products from the Admin Portal.
            </p>
            <a routerLink="/products" class="btn-primary mt-4">Explore Catalog</a>
          </div>
        } @else {
          <div class="mt-5 grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-4">
            @for (product of featuredProducts(); track product.productId) {
              <app-product-card [product]="product" />
            }
          </div>
        }
      </section>
    </div>
  `,
})
export class StorefrontHomeComponent implements OnInit {
  private readonly catalogApi = inject(CatalogApiService);
  private readonly guestTokenService = inject(GuestTokenService);

  protected readonly loading = signal(true);
  protected readonly categories = signal<CategoryNode[]>([]);
  protected readonly featuredProducts = signal<ProductCard[]>([]);

  ngOnInit(): void {
    this.catalogApi
      .getHome(12, this.guestTokenService.token())
      .pipe(
        catchError(() =>
          forkJoin({
            categories: this.catalogApi.getCategoryTree().pipe(catchError(() => of([]))),
            products: this.catalogApi
              .searchProducts({ page: 0, size: 12 })
              .pipe(map((p) => p.items), catchError(() => of([]))),
          }).pipe(
            map(({ categories, products }) => ({
              categories,
              featuredProducts: products,
              cartItemCount: 0,
              cartTotalQuantity: 0,
              cartAvailable: false,
            }))
          )
        )
      )
      .subscribe((home) => {
        this.categories.set(home.categories ?? []);
        this.featuredProducts.set(home.featuredProducts ?? []);
        this.loading.set(false);
      });
  }
}
