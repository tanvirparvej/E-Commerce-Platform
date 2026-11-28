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
      <section class="relative overflow-hidden rounded-3xl bg-gradient-to-br from-slate-900 via-indigo-950 to-slate-900 px-8 py-14 text-white shadow-xl sm:px-12 lg:py-18">
        <div class="relative z-10 max-w-2xl">
          <span class="inline-flex items-center gap-2 rounded-full bg-white/10 px-3 py-1 text-xs font-semibold tracking-wider text-indigo-200 uppercase backdrop-blur-xs">
            Event-Driven Microservices Storefront
          </span>
          <h1 class="mt-4 text-3xl font-black tracking-tight sm:text-5xl">
            Curated Tech & Lifestyle Essentials
          </h1>
          <p class="mt-4 text-base leading-relaxed text-slate-300">
            Browse real-time catalog projections, live multi-warehouse inventory badges, seamless guest-to-account cart merging, and idempotent saga checkout.
          </p>
          <div class="mt-8 flex flex-wrap gap-3">
            <a routerLink="/products" class="btn-primary bg-indigo-500 px-6 py-3 text-sm hover:bg-indigo-400">
              Shop Full Catalog
            </a>
            <a routerLink="/account/orders" class="btn-secondary border-white/20 bg-white/10 px-6 py-3 text-white hover:bg-white/20">
              Track My Orders
            </a>
          </div>
        </div>
        <div class="pointer-events-none absolute -top-24 -right-24 h-80 w-80 rounded-full bg-indigo-500/20 blur-3xl"></div>
        <div class="pointer-events-none absolute -bottom-24 right-24 h-64 w-64 rounded-full bg-emerald-500/15 blur-3xl"></div>
      </section>

      <!-- Categories Strip -->
      <section class="mt-10">
        <div class="flex items-center justify-between">
          <h2 class="text-xl font-extrabold text-slate-900">Shop by Category</h2>
          <a routerLink="/products" class="text-sm font-semibold text-indigo-600 hover:text-indigo-700">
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
                class="card-surface flex flex-col justify-between p-4 transition hover:border-indigo-300 hover:bg-indigo-50/40"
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
            <h2 class="text-xl font-extrabold text-slate-900">Featured Products</h2>
            <p class="mt-0.5 text-xs text-slate-500">Aggregated live via Storefront BFF</p>
          </div>
          <a routerLink="/products" class="text-sm font-semibold text-indigo-600 hover:text-indigo-700">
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
