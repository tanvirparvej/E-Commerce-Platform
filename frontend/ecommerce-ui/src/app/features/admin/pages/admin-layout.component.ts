import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthStore } from '../../../core/stores/auth.store';

@Component({
  selector: 'app-admin-layout',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    <div class="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
      <div class="mb-6 flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-amber-200 bg-amber-50/70 px-5 py-3.5">
        <div>
          <span class="text-xs font-bold tracking-wider text-amber-800 uppercase">Admin & Seller Console</span>
          <p class="text-xs text-amber-700">
            Signed in as {{ authStore.user()?.email }} ({{ authStore.roles().join(', ') }})
          </p>
        </div>
        <div class="flex flex-wrap gap-3 text-xs font-semibold">
          <a
            href="http://localhost:8080/swagger-ui.html"
            target="_blank"
            rel="noopener"
            class="rounded-lg border border-amber-300 bg-white px-3 py-1.5 text-amber-900 hover:bg-amber-100"
          >
            Gateway Swagger ↗
          </a>
        </div>
      </div>

      <div class="grid grid-cols-1 gap-8 lg:grid-cols-12">
        <aside class="lg:col-span-3">
          <div class="card-surface p-4">
            <h2 class="px-3 py-2 text-xs font-bold tracking-wider text-slate-500 uppercase">Management</h2>
            <nav class="mt-1 space-y-1">
              <a
                routerLink="/admin/products"
                routerLinkActive="bg-indigo-50 text-indigo-700 font-semibold"
                class="block rounded-xl px-3 py-2.5 text-sm text-slate-600 transition hover:bg-slate-100"
              >
                Products & Variants
              </a>
              <a
                routerLink="/admin/categories"
                routerLinkActive="bg-indigo-50 text-indigo-700 font-semibold"
                class="block rounded-xl px-3 py-2.5 text-sm text-slate-600 transition hover:bg-slate-100"
              >
                Categories
              </a>
              <a
                routerLink="/admin/inventory"
                routerLinkActive="bg-indigo-50 text-indigo-700 font-semibold"
                class="block rounded-xl px-3 py-2.5 text-sm text-slate-600 transition hover:bg-slate-100"
              >
                Inventory Stock
              </a>
              <a
                routerLink="/admin/orders"
                routerLinkActive="bg-indigo-50 text-indigo-700 font-semibold"
                class="block rounded-xl px-3 py-2.5 text-sm text-slate-600 transition hover:bg-slate-100"
              >
                Orders & Shipments
              </a>
            </nav>
          </div>
        </aside>

        <main class="lg:col-span-9">
          <router-outlet />
        </main>
      </div>
    </div>
  `,
})
export class AdminLayoutComponent {
  protected readonly authStore = inject(AuthStore);
}
