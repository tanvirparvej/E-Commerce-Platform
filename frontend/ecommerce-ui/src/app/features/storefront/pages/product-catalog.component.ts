import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { toObservable } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { catchError, debounceTime, distinctUntilChanged, of, switchMap, tap } from 'rxjs';
import { PageResponse } from '../../../core/models/api.model';
import { CategoryNode, ProductCard } from '../../../core/models/catalog.model';
import { CatalogApiService } from '../../../core/services/catalog-api.service';
import { ProductCardComponent } from '../components/product-card.component';

interface FlatCategory {
  id: string;
  name: string;
  slug: string;
  depth: number;
}

@Component({
  selector: 'app-product-catalog',
  standalone: true,
  imports: [FormsModule, ProductCardComponent],
  template: `
    <div class="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
      <div class="mb-6 flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 class="font-display text-3xl font-bold tracking-tight text-slate-900 sm:text-4xl">Our Collection</h1>
          <p class="mt-1 text-sm text-slate-500">
            Sarees, salwar kameez, kurtis, hijabs and modest wear for every occasion
          </p>
        </div>

        <div class="flex flex-wrap items-center gap-3">
          <div class="relative min-w-64 flex-1 sm:flex-initial">
            <input
              type="search"
              [ngModel]="searchQuery()"
              (ngModelChange)="onSearchChange($event)"
              placeholder="Search products (debounced)..."
              class="input-field"
              aria-label="Search products"
            />
          </div>
          <select
            [ngModel]="sort()"
            (ngModelChange)="onSortChange($event)"
            class="input-field w-auto"
            aria-label="Sort products"
          >
            <option value="">Relevance / Default</option>
            <option value="price_asc">Price: Low to High</option>
            <option value="price_desc">Price: High to Low</option>
            <option value="newest">Newest</option>
          </select>
        </div>
      </div>

      <div class="grid grid-cols-1 gap-8 lg:grid-cols-12">
        <!-- Category & Filter Sidebar -->
        <aside class="lg:col-span-3">
          <div class="card-surface sticky top-24 space-y-6 p-5">
            <div>
              <div class="flex items-center justify-between">
                <h2 class="text-xs font-bold tracking-wider text-slate-500 uppercase">Categories</h2>
                @if (hasActiveFilters()) {
                  <button
                    type="button"
                    (click)="resetFilters()"
                    class="text-xs font-semibold text-brand-600 hover:text-brand-700"
                  >
                    Reset
                  </button>
                }
              </div>

              <ul class="mt-3 space-y-1">
                <li>
                  <button
                    type="button"
                    (click)="selectCategory('')"
                    class="w-full rounded-xl px-3 py-2 text-left text-sm font-medium transition"
                    [class]="
                      selectedCategory() === ''
                        ? 'bg-brand-50 font-semibold text-brand-700'
                        : 'text-slate-600 hover:bg-slate-100'
                    "
                  >
                    All Categories
                  </button>
                </li>
                @for (cat of flatCategories(); track cat.id) {
                  <li>
                    <button
                      type="button"
                      (click)="selectCategory(cat.slug)"
                      class="w-full rounded-xl px-3 py-2 text-left text-sm transition"
                      [style.padding-left.px]="12 + cat.depth * 14"
                      [class]="
                        selectedCategory() === cat.slug
                          ? 'bg-brand-50 font-semibold text-brand-700'
                          : 'text-slate-600 hover:bg-slate-100'
                      "
                    >
                      {{ cat.name }}
                    </button>
                  </li>
                }
              </ul>
            </div>

            <div class="border-t border-slate-100 pt-5">
              <label class="label-text" for="brandFilter">Brand</label>
              <input
                id="brandFilter"
                type="text"
                [ngModel]="brand()"
                (ngModelChange)="onBrandChange($event)"
                placeholder="e.g. Astha, Aarong..."
                class="input-field"
              />
            </div>

            <div class="border-t border-slate-100 pt-5">
              <span class="label-text">Price Range (৳)</span>
              <div class="grid grid-cols-2 gap-2">
                <input
                  type="number"
                  min="0"
                  [ngModel]="minPriceDollars()"
                  (ngModelChange)="onMinPriceChange($event)"
                  placeholder="Min ৳"
                  class="input-field"
                />
                <input
                  type="number"
                  min="0"
                  [ngModel]="maxPriceDollars()"
                  (ngModelChange)="onMaxPriceChange($event)"
                  placeholder="Max ৳"
                  class="input-field"
                />
              </div>
            </div>
          </div>
        </aside>

        <!-- Product Grid -->
        <main class="lg:col-span-9">
          @if (loading()) {
            <div class="grid grid-cols-1 gap-6 sm:grid-cols-2 xl:grid-cols-3">
              @for (item of [1, 2, 3, 4, 5, 6]; track item) {
                <div class="h-76 animate-pulse rounded-2xl bg-slate-200"></div>
              }
            </div>
          } @else if (productsPage().items.length === 0) {
            <div class="card-surface p-12 text-center">
              <p class="text-base font-bold text-slate-900">No matching products found</p>
              <p class="mt-1 text-sm text-slate-500">
                Try clearing your search query or adjusting the category and price filters.
              </p>
              <button type="button" (click)="resetFilters()" class="btn-primary mt-5">
                Clear Filters
              </button>
            </div>
          } @else {
            <div class="mb-4 flex items-center justify-between text-xs text-slate-500">
              <span>
                Showing <strong class="text-slate-800">{{ productsPage().items.length }}</strong> of
                <strong class="text-slate-800">{{ productsPage().totalElements }}</strong> products
              </span>
              <span>Page {{ productsPage().page + 1 }} of {{ Math.max(productsPage().totalPages, 1) }}</span>
            </div>

            <div class="grid grid-cols-1 gap-6 sm:grid-cols-2 xl:grid-cols-3">
              @for (product of productsPage().items; track product.productId) {
                <app-product-card [product]="product" />
              }
            </div>

            @if (productsPage().totalPages > 1) {
              <div class="mt-8 flex items-center justify-center gap-3">
                <button
                  type="button"
                  (click)="goToPage(page() - 1)"
                  [disabled]="page() === 0"
                  class="btn-secondary"
                >
                  Previous
                </button>
                <span class="text-sm font-semibold text-slate-700">
                  Page {{ page() + 1 }} / {{ productsPage().totalPages }}
                </span>
                <button
                  type="button"
                  (click)="goToPage(page() + 1)"
                  [disabled]="productsPage().last"
                  class="btn-secondary"
                >
                  Next
                </button>
              </div>
            }
          }
        </main>
      </div>
    </div>
  `,
})
export class ProductCatalogComponent implements OnInit {
  private readonly catalogApi = inject(CatalogApiService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  protected readonly Math = Math;

  protected readonly searchQuery = signal('');
  protected readonly selectedCategory = signal('');
  protected readonly brand = signal('');
  protected readonly minPriceDollars = signal<number | null>(null);
  protected readonly maxPriceDollars = signal<number | null>(null);
  protected readonly sort = signal('');
  protected readonly page = signal(0);

  protected readonly loading = signal(true);
  protected readonly categories = signal<CategoryNode[]>([]);
  protected readonly productsPage = signal<PageResponse<ProductCard>>({
    items: [],
    page: 0,
    size: 12,
    totalElements: 0,
    totalPages: 0,
    last: true,
  });

  protected readonly flatCategories = computed(() => {
    const out: FlatCategory[] = [];
    const walk = (nodes: CategoryNode[], depth: number): void => {
      for (const node of nodes) {
        out.push({ id: node.id, name: node.name, slug: node.slug, depth });
        if (node.children?.length) {
          walk(node.children, depth + 1);
        }
      }
    };
    walk(this.categories(), 0);
    return out;
  });

  protected readonly hasActiveFilters = computed(
    () =>
      Boolean(this.searchQuery().trim()) ||
      Boolean(this.selectedCategory()) ||
      Boolean(this.brand().trim()) ||
      this.minPriceDollars() !== null ||
      this.maxPriceDollars() !== null
  );

  private readonly filterParams = computed(() => ({
    q: this.searchQuery().trim() || undefined,
    category: this.selectedCategory() || undefined,
    brand: this.brand().trim() || undefined,
    minPrice: this.minPriceDollars() != null ? Math.round(this.minPriceDollars()! * 100) : undefined,
    maxPrice: this.maxPriceDollars() != null ? Math.round(this.maxPriceDollars()! * 100) : undefined,
    sort: this.sort() || undefined,
    page: this.page(),
    size: 12,
  }));

  constructor() {
    toObservable(this.filterParams)
      .pipe(
        debounceTime(280),
        distinctUntilChanged((a, b) => JSON.stringify(a) === JSON.stringify(b)),
        tap(() => this.loading.set(true)),
        switchMap((params) =>
          this.catalogApi.searchProducts(params).pipe(
            catchError(() =>
              of<PageResponse<ProductCard>>({
                items: [],
                page: 0,
                size: 12,
                totalElements: 0,
                totalPages: 0,
                last: true,
              })
            )
          )
        )
      )
      .subscribe((res) => {
        this.productsPage.set(res);
        this.loading.set(false);
      });
  }

  ngOnInit(): void {
    this.catalogApi
      .getCategoryTree()
      .pipe(catchError(() => of([])))
      .subscribe((tree) => this.categories.set(tree));

    this.route.queryParamMap.subscribe((params) => {
      const q = params.get('q') ?? '';
      const category = params.get('category') ?? '';
      this.searchQuery.set(q);
      this.selectedCategory.set(category);
      this.page.set(0);
    });
  }

  protected onSearchChange(value: string): void {
    this.searchQuery.set(value);
    this.page.set(0);
  }

  protected selectCategory(slug: string): void {
    this.selectedCategory.set(slug);
    this.page.set(0);
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { category: slug || null },
      queryParamsHandling: 'merge',
    });
  }

  protected onBrandChange(value: string): void {
    this.brand.set(value);
    this.page.set(0);
  }

  protected onMinPriceChange(value: number | string | null): void {
    const parsed = value === '' || value === null ? null : Number(value);
    this.minPriceDollars.set(Number.isFinite(parsed) ? parsed : null);
    this.page.set(0);
  }

  protected onMaxPriceChange(value: number | string | null): void {
    const parsed = value === '' || value === null ? null : Number(value);
    this.maxPriceDollars.set(Number.isFinite(parsed) ? parsed : null);
    this.page.set(0);
  }

  protected onSortChange(value: string): void {
    this.sort.set(value);
    this.page.set(0);
  }

  protected goToPage(nextPage: number): void {
    if (nextPage < 0) {
      return;
    }
    this.page.set(nextPage);
  }

  protected resetFilters(): void {
    this.searchQuery.set('');
    this.selectedCategory.set('');
    this.brand.set('');
    this.minPriceDollars.set(null);
    this.maxPriceDollars.set(null);
    this.sort.set('');
    this.page.set(0);
    void this.router.navigate(['/products']);
  }
}
