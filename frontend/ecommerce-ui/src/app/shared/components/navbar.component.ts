import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { AuthStore } from '../../core/stores/auth.store';
import { CartStore } from '../../core/stores/cart.store';
import { ToastStore } from '../../core/stores/toast.store';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, FormsModule],
  template: `
    <header class="sticky top-0 z-30 border-b border-brand-100/70 bg-white/95 backdrop-blur-md">
      <!-- Announcement bar -->
      <div class="bg-brand-950 px-4 py-1.5 text-center text-[11px] font-medium tracking-wide text-brand-100">
        Cash on Delivery across Bangladesh · Free delivery in Dhaka on orders over ৳2,000
      </div>

      <div class="mx-auto flex max-w-7xl items-center justify-between gap-4 px-4 py-3 sm:px-6 lg:px-8">
        <div class="flex items-center gap-7">
          <a routerLink="/" class="flex flex-col leading-none">
            <span class="font-display text-2xl font-bold tracking-tight text-brand-900">Astha</span>
            <span class="mt-1 text-[9px] font-semibold tracking-[0.28em] text-gold-600 uppercase">Toma's Collection</span>
          </a>

          <nav class="hidden items-center gap-1 md:flex">
            <a
              routerLink="/"
              routerLinkActive="bg-brand-50 text-brand-700"
              [routerLinkActiveOptions]="{ exact: true }"
              class="rounded-xl px-3 py-2 text-sm font-medium text-slate-600 transition hover:bg-slate-100 hover:text-slate-900"
            >
              Home
            </a>
            <a
              routerLink="/products"
              routerLinkActive="bg-brand-50 text-brand-700"
              class="rounded-xl px-3 py-2 text-sm font-medium text-slate-600 transition hover:bg-slate-100 hover:text-slate-900"
            >
              Shop
            </a>
            @if (authStore.isAuthenticated()) {
              <a
                routerLink="/account"
                routerLinkActive="bg-brand-50 text-brand-700"
                class="rounded-xl px-3 py-2 text-sm font-medium text-slate-600 transition hover:bg-slate-100 hover:text-slate-900"
              >
                Account
              </a>
            }
            @if (authStore.isAdminOrSeller()) {
              <a
                routerLink="/admin"
                routerLinkActive="bg-amber-50 text-amber-800"
                class="rounded-xl px-3 py-2 text-sm font-semibold text-amber-700 transition hover:bg-amber-50"
              >
                Admin Portal
              </a>
            }
          </nav>
        </div>

        <form (ngSubmit)="submitSearch()" class="hidden max-w-md flex-1 lg:block">
          <div class="relative">
            <input
              type="search"
              [(ngModel)]="searchTerm"
              name="navSearch"
              placeholder="Search sarees, kurtis, hijabs..."
              class="w-full rounded-xl border border-slate-200 bg-slate-50 py-2 pr-10 pl-4 text-sm text-slate-900 placeholder:text-slate-400 focus:border-brand-500 focus:bg-white focus:ring-2 focus:ring-brand-500/20 focus:outline-none"
            />
            <button
              type="submit"
              class="absolute top-1/2 right-2.5 -translate-y-1/2 rounded-lg px-2 py-1 text-xs font-semibold text-slate-500 hover:text-brand-600"
              aria-label="Search catalog"
            >
              Go
            </button>
          </div>
        </form>

        <div class="flex items-center gap-2.5">
          <button
            type="button"
            (click)="cartStore.openDrawer()"
            class="relative inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-sm font-semibold text-slate-700 shadow-xs transition hover:bg-slate-50"
            aria-label="Open cart"
          >
            <span>Cart</span>
            <span
              class="inline-flex h-5 min-w-5 items-center justify-center rounded-full bg-brand-600 px-1.5 text-[11px] font-bold text-white"
            >
              {{ cartStore.totalQuantity() }}
            </span>
          </button>

          @if (authStore.isAuthenticated()) {
            <div class="hidden items-center gap-2 sm:flex">
              <a
                routerLink="/account/profile"
                class="rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
              >
                {{ authStore.user()?.email || 'My Account' }}
              </a>
              <button
                type="button"
                (click)="logout()"
                class="rounded-xl px-3 py-2 text-sm font-medium text-slate-600 transition hover:bg-rose-50 hover:text-rose-700"
              >
                Logout
              </button>
            </div>
          } @else {
            <div class="flex items-center gap-2">
              <a routerLink="/auth/login" class="btn-secondary py-2">Sign in</a>
              <a routerLink="/auth/register" class="btn-primary hidden py-2 sm:inline-flex">Create account</a>
            </div>
          }
        </div>
      </div>
    </header>
  `,
})
export class NavbarComponent {
  protected readonly authStore = inject(AuthStore);
  protected readonly cartStore = inject(CartStore);
  private readonly toastStore = inject(ToastStore);
  private readonly router = inject(Router);

  protected readonly searchTerm = signal('');

  protected submitSearch(): void {
    const q = this.searchTerm().trim();
    void this.router.navigate(['/products'], {
      queryParams: q ? { q } : {},
    });
  }

  protected logout(): void {
    this.authStore.logout(true).subscribe(() => {
      this.cartStore.resetLocalState();
      this.toastStore.info('Signed Out', 'Your session has been closed.');
    });
  }
}
