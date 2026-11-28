import { KeyValuePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { catchError, map, of, switchMap } from 'rxjs';
import { ProductDetailBff, VariantStock } from '../../../core/models/catalog.model';
import { CatalogApiService } from '../../../core/services/catalog-api.service';
import { CartStore } from '../../../core/stores/cart.store';
import { MoneyPipe } from '../../../core/utils/money.pipe';
import { StatusBadgeComponent } from '../../../shared/components/status-badge.component';

@Component({
  selector: 'app-product-detail',
  standalone: true,
  imports: [RouterLink, KeyValuePipe, MoneyPipe, StatusBadgeComponent],
  template: `
    <div class="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
      <nav class="mb-6 flex items-center gap-2 text-xs font-medium text-slate-500">
        <a routerLink="/" class="hover:text-indigo-600">Home</a>
        <span>/</span>
        <a routerLink="/products" class="hover:text-indigo-600">Catalog</a>
        @if (product(); as p) {
          <span>/</span>
          <span class="truncate text-slate-800">{{ p.name }}</span>
        }
      </nav>

      @if (loading()) {
        <div class="grid grid-cols-1 gap-10 lg:grid-cols-2">
          <div class="aspect-square animate-pulse rounded-3xl bg-slate-200"></div>
          <div class="space-y-4">
            <div class="h-8 w-2/3 animate-pulse rounded-xl bg-slate-200"></div>
            <div class="h-6 w-1/3 animate-pulse rounded-xl bg-slate-200"></div>
            <div class="h-32 animate-pulse rounded-2xl bg-slate-200"></div>
          </div>
        </div>
      } @else if (!product()) {
        <div class="card-surface p-12 text-center">
          <h1 class="text-xl font-bold text-slate-900">Product Not Found</h1>
          <p class="mt-2 text-sm text-slate-500">The requested product could not be located.</p>
          <a routerLink="/products" class="btn-primary mt-5">Back to Catalog</a>
        </div>
      } @else {
        @let p = product()!;
        <div class="grid grid-cols-1 gap-10 lg:grid-cols-12">
          <!-- Images -->
          <div class="lg:col-span-6">
            <div class="card-surface overflow-hidden">
              <div class="aspect-square w-full bg-slate-100">
                @if (activeImage()) {
                  <img [src]="activeImage()" [alt]="p.name" class="h-full w-full object-cover" />
                } @else {
                  <div class="flex h-full w-full items-center justify-center text-sm font-bold text-slate-400">
                    NO PRODUCT IMAGE
                  </div>
                }
              </div>
            </div>

            @if (p.images.length > 1) {
              <div class="mt-4 grid grid-cols-5 gap-3">
                @for (img of p.images; track img.url) {
                  <button
                    type="button"
                    (click)="selectedImageUrl.set(img.url)"
                    class="aspect-square overflow-hidden rounded-xl border-2 bg-slate-100 transition"
                    [class]="
                      activeImage() === img.url
                        ? 'border-indigo-600 ring-2 ring-indigo-600/20'
                        : 'border-slate-200 hover:border-slate-300'
                    "
                  >
                    <img [src]="img.url" [alt]="img.altText || p.name" class="h-full w-full object-cover" />
                  </button>
                }
              </div>
            }
          </div>

          <!-- Info + Variant Picker -->
          <div class="lg:col-span-6">
            <div class="flex flex-wrap items-center gap-2">
              @if (p.brandName) {
                <span class="rounded-full bg-slate-100 px-3 py-1 text-xs font-bold text-slate-700">
                  {{ p.brandName }}
                </span>
              }
              <span class="rounded-full bg-indigo-50 px-3 py-1 text-xs font-semibold text-indigo-700">
                {{ p.categoryPath }}
              </span>
              <app-status-badge [status]="stockBadgeStatus()" />
            </div>

            <h1 class="mt-3 text-3xl font-black tracking-tight text-slate-900">{{ p.name }}</h1>

            <div class="mt-4 flex items-baseline gap-3">
              <span class="text-3xl font-black text-slate-900">
                {{ (selectedVariant()?.priceCents ?? p.minPriceCents) | money : (selectedVariant()?.currency || p.currency) }}
              </span>
              @if (selectedVariant(); as v) {
                <span class="font-mono text-xs text-slate-500">SKU: {{ v.sku }}</span>
              }
            </div>

            @if (selectedVariant(); as v) {
              <div class="mt-3 flex items-center gap-2 text-xs">
                @if (!p.inventoryAvailable) {
                  <span class="rounded-lg bg-amber-50 px-2.5 py-1 font-medium text-amber-800">
                    Live stock check degraded (inventory-service unreachable)
                  </span>
                } @else if (v.inStock) {
                  <span class="rounded-lg bg-emerald-50 px-2.5 py-1 font-semibold text-emerald-700">
                    Live Stock: {{ v.availableQty ?? 'Available' }} units ready to ship
                  </span>
                } @else {
                  <span class="rounded-lg bg-rose-50 px-2.5 py-1 font-semibold text-rose-700">
                    Currently out of stock for this variant
                  </span>
                }
              </div>
            }

            @if (p.description) {
              <p class="mt-5 text-sm leading-relaxed text-slate-600">{{ p.description }}</p>
            }

            <!-- Variant Picker -->
            @if (p.variants.length > 0) {
              <div class="mt-6">
                <h2 class="label-text">Select Variant</h2>
                <div class="mt-2 grid grid-cols-1 gap-2.5 sm:grid-cols-2">
                  @for (variant of p.variants; track variant.variantId) {
                    <button
                      type="button"
                      (click)="selectVariant(variant)"
                      class="rounded-2xl border p-3.5 text-left transition"
                      [class]="
                        selectedVariant()?.variantId === variant.variantId
                          ? 'border-indigo-600 bg-indigo-50/50 ring-2 ring-indigo-600/20'
                          : 'border-slate-200 bg-white hover:border-slate-300'
                      "
                    >
                      <div class="flex items-center justify-between gap-2">
                        <span class="text-sm font-bold text-slate-900">
                          {{ variant.title || variant.sku }}
                        </span>
                        <span class="text-sm font-extrabold text-indigo-700">
                          {{ variant.priceCents | money : variant.currency }}
                        </span>
                      </div>
                      <div class="mt-1 flex items-center justify-between text-xs text-slate-500">
                        <span class="font-mono">{{ variant.sku }}</span>
                        <span [class]="variant.inStock ? 'font-semibold text-emerald-700' : 'font-semibold text-rose-600'">
                          {{ variant.inStock ? (variant.availableQty != null ? variant.availableQty + ' left' : 'In Stock') : 'Out of stock' }}
                        </span>
                      </div>
                    </button>
                  }
                </div>
              </div>
            }

            <!-- Quantity & Add to Cart -->
            <div class="mt-8 flex flex-wrap items-center gap-4">
              <div class="inline-flex items-center rounded-xl border border-slate-300 bg-white">
                <button
                  type="button"
                  (click)="decrementQty()"
                  class="px-4 py-2.5 text-base font-bold text-slate-600 hover:text-slate-900"
                >
                  −
                </button>
                <span class="min-w-10 text-center text-sm font-bold text-slate-900">{{ quantity() }}</span>
                <button
                  type="button"
                  (click)="incrementQty()"
                  class="px-4 py-2.5 text-base font-bold text-slate-600 hover:text-slate-900"
                >
                  +
                </button>
              </div>

              <button
                type="button"
                (click)="addToCart()"
                [disabled]="!canAddToCart() || adding()"
                class="btn-primary flex-1 py-3 text-base"
              >
                {{ adding() ? 'Adding...' : canAddToCart() ? 'Add to Cart' : 'Unavailable' }}
              </button>
            </div>

            <!-- Attributes -->
            @if ((p.attributes | keyvalue).length > 0) {
              <div class="card-surface mt-8 p-5">
                <h3 class="label-text mb-3">Specifications</h3>
                <dl class="grid grid-cols-2 gap-3 text-sm">
                  @for (attr of p.attributes | keyvalue; track attr.key) {
                    <div>
                      <dt class="text-xs font-medium text-slate-500">{{ attr.key }}</dt>
                      <dd class="font-semibold text-slate-900">{{ attr.value }}</dd>
                    </div>
                  }
                </dl>
              </div>
            }
          </div>
        </div>
      }
    </div>
  `,
})
export class ProductDetailComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly catalogApi = inject(CatalogApiService);
  private readonly cartStore = inject(CartStore);

  protected readonly loading = signal(true);
  protected readonly adding = signal(false);
  protected readonly product = signal<ProductDetailBff | null>(null);
  protected readonly selectedVariant = signal<VariantStock | null>(null);
  protected readonly selectedImageUrl = signal<string | null>(null);
  protected readonly quantity = signal(1);

  protected readonly activeImage = computed(
    () => this.selectedImageUrl() || this.product()?.primaryImage || this.product()?.images?.[0]?.url || null
  );

  protected readonly stockBadgeStatus = computed(() => {
    const v = this.selectedVariant();
    if (v) {
      return v.inStock ? 'IN_STOCK' : 'OUT_OF_STOCK';
    }
    return this.product()?.inStock ? 'IN_STOCK' : 'OUT_OF_STOCK';
  });

  protected readonly canAddToCart = computed(() => {
    const v = this.selectedVariant();
    if (!v) {
      return false;
    }
    if (this.product()?.inventoryAvailable && !v.inStock) {
      return false;
    }
    return true;
  });

  ngOnInit(): void {
    this.route.paramMap
      .pipe(
        switchMap((params) => {
          const slug = params.get('slug') ?? '';
          this.loading.set(true);
          return this.catalogApi.getProductDetailBff(slug).pipe(
            catchError(() =>
              this.catalogApi.getProductDetailCatalog(slug).pipe(
                map(
                  (catalogProduct): ProductDetailBff => ({
                    ...catalogProduct,
                    inventoryAvailable: false,
                    variants: catalogProduct.variants.map((v) => ({
                      ...v,
                      inStock: catalogProduct.inStock,
                      availableQty: null,
                    })),
                  })
                ),
                catchError(() => of(null))
              )
            )
          );
        })
      )
      .subscribe((detail) => {
        this.product.set(detail);
        this.selectedVariant.set(detail?.variants?.[0] ?? null);
        this.selectedImageUrl.set(detail?.primaryImage ?? detail?.images?.[0]?.url ?? null);
        this.quantity.set(1);
        this.loading.set(false);
      });
  }

  protected selectVariant(variant: VariantStock): void {
    this.selectedVariant.set(variant);
    this.quantity.set(1);
  }

  protected decrementQty(): void {
    this.quantity.update((q) => Math.max(1, q - 1));
  }

  protected incrementQty(): void {
    const max = this.selectedVariant()?.availableQty ?? 99;
    this.quantity.update((q) => Math.min(Math.max(1, max), q + 1));
  }

  protected addToCart(): void {
    const sku = this.selectedVariant()?.sku;
    if (!sku) {
      return;
    }
    this.adding.set(true);
    this.cartStore.addItem(sku, this.quantity(), true).subscribe({
      next: () => this.adding.set(false),
      error: () => this.adding.set(false),
    });
  }
}
