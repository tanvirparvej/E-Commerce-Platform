import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { catchError, of } from 'rxjs';
import { CategoryNode, ProductCard } from '../../../core/models/catalog.model';
import { AdminApiService } from '../../../core/services/admin-api.service';
import { CatalogApiService } from '../../../core/services/catalog-api.service';
import { ToastStore } from '../../../core/stores/toast.store';
import { MoneyPipe } from '../../../core/utils/money.pipe';
import { StatusBadgeComponent } from '../../../shared/components/status-badge.component';

@Component({
  selector: 'app-admin-products',
  standalone: true,
  imports: [ReactiveFormsModule, FormsModule, RouterLink, MoneyPipe, StatusBadgeComponent],
  template: `
    <div class="space-y-6">
      <!-- Product List -->
      <section class="card-surface p-6">
        <div class="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h1 class="text-xl font-black text-slate-900">Product Catalog Manager</h1>
            <p class="mt-1 text-sm text-slate-500">Create products, add variants, or archive items</p>
          </div>

          <div class="flex items-center gap-3">
            <input
              type="search"
              [ngModel]="search()"
              (ngModelChange)="search.set($event); loadProducts()"
              placeholder="Filter products..."
              class="input-field w-48"
            />
            <button type="button" (click)="showCreateForm.set(!showCreateForm())" class="btn-primary">
              {{ showCreateForm() ? 'Hide Form' : '+ New Product' }}
            </button>
          </div>
        </div>

        @if (loading()) {
          <div class="mt-6 h-40 animate-pulse rounded-2xl bg-slate-100"></div>
        } @else if (products().length === 0) {
          <p class="mt-6 text-sm text-slate-500">No products found.</p>
        } @else {
          <div class="mt-6 overflow-x-auto">
            <table class="min-w-full divide-y divide-slate-200 text-left text-sm">
              <thead class="text-xs font-bold tracking-wider text-slate-500 uppercase">
                <tr>
                  <th class="py-3 pr-4">Product</th>
                  <th class="py-3 pr-4">Category</th>
                  <th class="py-3 pr-4">Price</th>
                  <th class="py-3 pr-4">Stock</th>
                  <th class="py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                @for (p of products(); track p.productId) {
                  <tr>
                    <td class="py-3.5 pr-4">
                      <p class="font-bold text-slate-900">{{ p.name }}</p>
                      <p class="font-mono text-xs text-slate-500">{{ p.slug }}</p>
                    </td>
                    <td class="py-3.5 pr-4 text-xs text-slate-600">{{ p.categoryPath }}</td>
                    <td class="py-3.5 pr-4 font-semibold text-slate-900">
                      {{ p.minPriceCents | money : p.currency }}
                    </td>
                    <td class="py-3.5 pr-4">
                      <app-status-badge [status]="p.inStock ? 'IN_STOCK' : 'OUT_OF_STOCK'" />
                    </td>
                    <td class="py-3.5 text-right">
                      <div class="inline-flex items-center gap-3 text-xs font-semibold">
                        <a [routerLink]="['/products', p.slug]" class="text-brand-600 hover:text-brand-700">
                          View
                        </a>
                        <button
                          type="button"
                          (click)="selectProductForVariant(p.productId, p.name)"
                          class="text-emerald-700 hover:text-emerald-800"
                        >
                          + Variant
                        </button>
                        <button
                          type="button"
                          (click)="archiveProduct(p.productId)"
                          class="text-rose-600 hover:text-rose-700"
                        >
                          Archive
                        </button>
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </section>

      <!-- Create Product Form -->
      @if (showCreateForm()) {
        <section class="card-surface p-6">
          <h2 class="text-lg font-extrabold text-slate-900">Create New Product + Initial SKU</h2>
          <form [formGroup]="productForm" (ngSubmit)="createProduct()" class="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label class="label-text" for="prodName">Product Name</label>
              <input id="prodName" type="text" formControlName="name" (input)="syncSlug()" class="input-field" />
            </div>
            <div>
              <label class="label-text" for="prodSlug">Slug</label>
              <input id="prodSlug" type="text" formControlName="slug" class="input-field" />
            </div>
            <div>
              <label class="label-text" for="prodCategory">Category</label>
              <select id="prodCategory" formControlName="categoryId" class="input-field">
                <option value="">Select category...</option>
                @for (c of flatCategories(); track c.id) {
                  <option [value]="c.id">{{ c.name }} ({{ c.slug }})</option>
                }
              </select>
            </div>
            <div>
              <label class="label-text" for="prodStatus">Status</label>
              <select id="prodStatus" formControlName="status" class="input-field">
                <option value="ACTIVE">ACTIVE</option>
                <option value="DRAFT">DRAFT</option>
              </select>
            </div>
            <div class="sm:col-span-2">
              <label class="label-text" for="prodDesc">Description</label>
              <textarea id="prodDesc" rows="2" formControlName="description" class="input-field"></textarea>
            </div>
            <div class="sm:col-span-2">
              <label class="label-text" for="prodImage">Primary Image URL (Optional)</label>
              <input id="prodImage" type="url" formControlName="imageUrl" class="input-field" placeholder="https://cdn.example.com/saree-red.jpg" />
              <p class="mt-1 text-[11px] text-slate-500">
                Paste a public image URL (JPG/PNG/WebP). It is shown as the product photo.
              </p>
              @if (productForm.controls.imageUrl.value) {
                <img
                  [src]="productForm.controls.imageUrl.value"
                  alt="Preview"
                  class="mt-2 h-28 w-28 rounded-xl border border-slate-200 object-cover"
                  (error)="imagePreviewFailed.set(true)"
                  (load)="imagePreviewFailed.set(false)"
                />
                @if (imagePreviewFailed()) {
                  <p class="mt-1 text-[11px] font-semibold text-rose-600">Image could not be loaded from that URL.</p>
                }
              }
            </div>

            <div class="border-t border-slate-100 pt-4 sm:col-span-2">
              <p class="text-xs font-bold tracking-wider text-slate-500 uppercase">Initial Variant</p>
            </div>
            <div>
              <label class="label-text" for="varSku">SKU</label>
              <input id="varSku" type="text" formControlName="sku" placeholder="SKU-ITEM-001" class="input-field" />
            </div>
            <div>
              <label class="label-text" for="varTitle">Variant Title</label>
              <input id="varTitle" type="text" formControlName="variantTitle" placeholder="Standard / Black" class="input-field" />
            </div>
            <div>
              <label class="label-text" for="varPrice">Price (৳ Taka)</label>
              <input id="varPrice" type="number" min="0" step="1" formControlName="priceCents" class="input-field" />
            </div>
            <div>
              <label class="label-text" for="varCurrency">Currency</label>
              <input id="varCurrency" type="text" formControlName="currency" class="input-field" />
            </div>

            <div class="sm:col-span-2">
              <button type="submit" [disabled]="productForm.invalid || saving()" class="btn-primary">
                {{ saving() ? 'Creating...' : 'Create Product' }}
              </button>
            </div>
          </form>
        </section>
      }

      <!-- Add Variant Form -->
      @if (variantTargetId()) {
        <section class="card-surface p-6">
          <div class="flex items-center justify-between">
            <h2 class="text-lg font-extrabold text-slate-900">Add Variant to {{ variantTargetName() }}</h2>
            <button type="button" (click)="variantTargetId.set(null)" class="text-xs font-semibold text-slate-500">
              Close
            </button>
          </div>

          <form [formGroup]="variantForm" (ngSubmit)="addVariant()" class="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-4">
            <div>
              <label class="label-text" for="addVarSku">SKU</label>
              <input id="addVarSku" type="text" formControlName="sku" class="input-field" />
            </div>
            <div>
              <label class="label-text" for="addVarTitle">Title</label>
              <input id="addVarTitle" type="text" formControlName="title" class="input-field" />
            </div>
            <div>
              <label class="label-text" for="addVarPrice">Price (৳ Taka)</label>
              <input id="addVarPrice" type="number" min="0" step="1" formControlName="priceCents" class="input-field" />
            </div>
            <div class="flex items-end">
              <button type="submit" [disabled]="variantForm.invalid || saving()" class="btn-primary w-full">
                Add Variant
              </button>
            </div>
          </form>
        </section>
      }
    </div>
  `,
})
export class AdminProductsComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly catalogApi = inject(CatalogApiService);
  private readonly adminApi = inject(AdminApiService);
  private readonly toastStore = inject(ToastStore);

  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly showCreateForm = signal(false);
  protected readonly search = signal('');
  protected readonly products = signal<ProductCard[]>([]);
  protected readonly categories = signal<CategoryNode[]>([]);
  protected readonly variantTargetId = signal<string | null>(null);
  protected readonly variantTargetName = signal('');
  protected readonly imagePreviewFailed = signal(false);

  protected readonly flatCategories = computed(() => {
    const list: { id: string; name: string; slug: string }[] = [];
    const walk = (nodes: CategoryNode[]): void => {
      for (const n of nodes) {
        list.push({ id: n.id, name: n.name, slug: n.slug });
        if (n.children?.length) {
          walk(n.children);
        }
      }
    };
    walk(this.categories());
    return list;
  });

  protected readonly productForm = this.fb.nonNullable.group({
    name: ['', [Validators.required]],
    slug: ['', [Validators.required]],
    categoryId: ['', [Validators.required]],
    status: ['ACTIVE'],
    description: [''],
    imageUrl: [''],
    sku: ['', [Validators.required]],
    variantTitle: ['Standard'],
    priceCents: [1990, [Validators.required, Validators.min(0)]],
    currency: ['BDT', [Validators.required, Validators.minLength(3), Validators.maxLength(3)]],
  });

  protected readonly variantForm = this.fb.nonNullable.group({
    sku: ['', [Validators.required]],
    title: [''],
    priceCents: [1990, [Validators.required, Validators.min(0)]],
  });

  ngOnInit(): void {
    this.loadProducts();
    this.catalogApi
      .getCategoryTree()
      .pipe(catchError(() => of([])))
      .subscribe((tree) => this.categories.set(tree));
  }

  protected loadProducts(): void {
    this.loading.set(true);
    this.catalogApi
      .searchProducts({ q: this.search() || undefined, page: 0, size: 30 })
      .pipe(catchError(() => of({ items: [], page: 0, size: 30, totalElements: 0, totalPages: 0, last: true })))
      .subscribe((res) => {
        this.products.set(res.items);
        this.loading.set(false);
      });
  }

  protected syncSlug(): void {
    const name = this.productForm.controls.name.value;
    const slug = name
      .toLowerCase()
      .trim()
      .replace(/[^a-z0-9]+/g, '-')
      .replace(/^-|-$/g, '');
    this.productForm.controls.slug.setValue(slug);
  }

  protected createProduct(): void {
    if (this.productForm.invalid || this.saving()) {
      return;
    }
    this.saving.set(true);
    const val = this.productForm.getRawValue();
    this.adminApi
      .createProduct({
        name: val.name.trim(),
        slug: val.slug.trim(),
        description: val.description.trim() || null,
        categoryId: val.categoryId,
        status: val.status,
        variants: [
          {
            sku: val.sku.trim(),
            title: val.variantTitle.trim() || null,
            priceCents: Math.round(Number(val.priceCents) * 100),
            currency: val.currency.trim().toUpperCase(),
            status: 'ACTIVE',
          },
        ],
        images: val.imageUrl.trim()
          ? [{ url: val.imageUrl.trim(), altText: val.name.trim(), sortOrder: 0, primary: true }]
          : [],
      })
      .subscribe({
        next: (created) => {
          this.saving.set(false);
          this.showCreateForm.set(false);
          this.toastStore.success('Product Created', `${created.name} created and synced to CQRS read view.`);
          this.loadProducts();
        },
        error: () => this.saving.set(false),
      });
  }

  protected selectProductForVariant(productId: string, name: string): void {
    this.variantTargetId.set(productId);
    this.variantTargetName.set(name);
    this.variantForm.reset({ sku: '', title: '', priceCents: 1990 });
  }

  protected addVariant(): void {
    const productId = this.variantTargetId();
    if (!productId || this.variantForm.invalid || this.saving()) {
      return;
    }
    this.saving.set(true);
    const val = this.variantForm.getRawValue();
    this.adminApi
      .addVariant(productId, {
        sku: val.sku.trim(),
        title: val.title.trim() || null,
        priceCents: Math.round(Number(val.priceCents) * 100),
        currency: 'BDT',
        status: 'ACTIVE',
      })
      .subscribe({
        next: (v) => {
          this.saving.set(false);
          this.variantTargetId.set(null);
          this.toastStore.success('Variant Added', `SKU ${v.sku} added.`);
          this.loadProducts();
        },
        error: () => this.saving.set(false),
      });
  }

  protected archiveProduct(productId: string): void {
    this.adminApi.deleteProduct(productId).subscribe(() => {
      this.toastStore.info('Product Archived', 'Product removed from storefront catalog.');
      this.loadProducts();
    });
  }
}
