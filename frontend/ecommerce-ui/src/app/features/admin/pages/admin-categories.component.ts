import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { catchError, of } from 'rxjs';
import { CategoryNode } from '../../../core/models/catalog.model';
import { AdminApiService } from '../../../core/services/admin-api.service';
import { CatalogApiService } from '../../../core/services/catalog-api.service';
import { ToastStore } from '../../../core/stores/toast.store';

interface FlatCategoryRow {
  id: string;
  name: string;
  slug: string;
  path: string;
  sortOrder: number;
  depth: number;
}

@Component({
  selector: 'app-admin-categories',
  standalone: true,
  imports: [ReactiveFormsModule],
  template: `
    <div class="space-y-6">
      <section class="card-surface p-6">
        <h1 class="text-xl font-black text-slate-900">Category Tree Manager</h1>
        <p class="mt-1 text-sm text-slate-500">Creates categories and evicts catalog Redis cache</p>

        <form [formGroup]="form" (ngSubmit)="createCategory()" class="mt-5 grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label class="label-text" for="catName">Name</label>
            <input id="catName" type="text" formControlName="name" (input)="syncSlug()" class="input-field" />
          </div>
          <div>
            <label class="label-text" for="catSlug">Slug</label>
            <input id="catSlug" type="text" formControlName="slug" class="input-field" />
          </div>
          <div>
            <label class="label-text" for="catParent">Parent Category (Optional)</label>
            <select id="catParent" formControlName="parentId" class="input-field">
              <option value="">Root Category</option>
              @for (c of flatCategories(); track c.id) {
                <option [value]="c.id">{{ c.name }}</option>
              }
            </select>
          </div>
          <div>
            <label class="label-text" for="catOrder">Sort Order</label>
            <input id="catOrder" type="number" formControlName="sortOrder" class="input-field" />
          </div>
          <div class="sm:col-span-2">
            <button type="submit" [disabled]="form.invalid || saving()" class="btn-primary">
              {{ saving() ? 'Creating...' : 'Create Category' }}
            </button>
          </div>
        </form>
      </section>

      <section class="card-surface p-6">
        <h2 class="text-lg font-extrabold text-slate-900">Existing Categories</h2>
        @if (flatCategories().length === 0) {
          <p class="mt-4 text-sm text-slate-500">No categories found.</p>
        } @else {
          <ul class="mt-4 divide-y divide-slate-100">
            @for (c of flatCategories(); track c.id) {
              <li class="flex items-center justify-between py-3">
                <div [style.padding-left.px]="c.depth * 20">
                  <p class="text-sm font-bold text-slate-900">{{ c.name }}</p>
                  <p class="font-mono text-xs text-slate-500">slug: {{ c.slug }} • path: {{ c.path }}</p>
                </div>
                <button
                  type="button"
                  (click)="deleteCategory(c.id)"
                  class="text-xs font-semibold text-rose-600 hover:text-rose-700"
                >
                  Delete
                </button>
              </li>
            }
          </ul>
        }
      </section>
    </div>
  `,
})
export class AdminCategoriesComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly catalogApi = inject(CatalogApiService);
  private readonly adminApi = inject(AdminApiService);
  private readonly toastStore = inject(ToastStore);

  protected readonly saving = signal(false);
  protected readonly tree = signal<CategoryNode[]>([]);

  protected readonly flatCategories = computed(() => {
    const out: FlatCategoryRow[] = [];
    const walk = (nodes: CategoryNode[], depth: number): void => {
      for (const n of nodes) {
        out.push({ id: n.id, name: n.name, slug: n.slug, path: n.path, sortOrder: n.sortOrder, depth });
        if (n.children?.length) {
          walk(n.children, depth + 1);
        }
      }
    };
    walk(this.tree(), 0);
    return out;
  });

  protected readonly form = this.fb.nonNullable.group({
    name: ['', [Validators.required]],
    slug: ['', [Validators.required]],
    parentId: [''],
    sortOrder: [0],
  });

  ngOnInit(): void {
    this.loadTree();
  }

  protected loadTree(): void {
    this.catalogApi
      .getCategoryTree()
      .pipe(catchError(() => of([])))
      .subscribe((tree) => this.tree.set(tree));
  }

  protected syncSlug(): void {
    const slug = this.form.controls.name.value
      .toLowerCase()
      .trim()
      .replace(/[^a-z0-9]+/g, '-')
      .replace(/^-|-$/g, '');
    this.form.controls.slug.setValue(slug);
  }

  protected createCategory(): void {
    if (this.form.invalid || this.saving()) {
      return;
    }
    this.saving.set(true);
    const val = this.form.getRawValue();
    this.adminApi
      .createCategory({
        name: val.name.trim(),
        slug: val.slug.trim(),
        parentId: val.parentId || null,
        sortOrder: Number(val.sortOrder) || 0,
      })
      .subscribe({
        next: (created) => {
          this.saving.set(false);
          this.form.reset({ name: '', slug: '', parentId: '', sortOrder: 0 });
          this.toastStore.success('Category Created', `${created.name} created.`);
          this.loadTree();
        },
        error: () => this.saving.set(false),
      });
  }

  protected deleteCategory(id: string): void {
    this.adminApi.deleteCategory(id).subscribe(() => {
      this.toastStore.info('Category Deleted', 'Category removed.');
      this.loadTree();
    });
  }
}
