import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-account-layout',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    <div class="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
      <div class="grid grid-cols-1 gap-8 lg:grid-cols-12">
        <aside class="lg:col-span-3">
          <div class="card-surface p-4">
            <h2 class="px-3 py-2 text-xs font-bold tracking-wider text-slate-500 uppercase">Customer Account</h2>
            <nav class="mt-1 space-y-1">
              <a
                routerLink="/account/profile"
                routerLinkActive="bg-indigo-50 text-indigo-700 font-semibold"
                class="block rounded-xl px-3 py-2.5 text-sm text-slate-600 transition hover:bg-slate-100"
              >
                Profile
              </a>
              <a
                routerLink="/account/addresses"
                routerLinkActive="bg-indigo-50 text-indigo-700 font-semibold"
                class="block rounded-xl px-3 py-2.5 text-sm text-slate-600 transition hover:bg-slate-100"
              >
                Address Book
              </a>
              <a
                routerLink="/account/orders"
                routerLinkActive="bg-indigo-50 text-indigo-700 font-semibold"
                class="block rounded-xl px-3 py-2.5 text-sm text-slate-600 transition hover:bg-slate-100"
              >
                Order History
              </a>
              <a
                routerLink="/account/notifications"
                routerLinkActive="bg-indigo-50 text-indigo-700 font-semibold"
                class="block rounded-xl px-3 py-2.5 text-sm text-slate-600 transition hover:bg-slate-100"
              >
                Notifications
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
export class AccountLayoutComponent {}
