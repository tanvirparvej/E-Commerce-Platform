import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-footer',
  standalone: true,
  imports: [RouterLink],
  template: `
    <footer class="mt-16 border-t border-brand-100 bg-white">
      <div class="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
        <div class="grid grid-cols-1 gap-8 md:grid-cols-4">
          <div class="md:col-span-2">
            <p class="font-display text-2xl font-bold text-brand-900">Astha</p>
            <p class="mt-1 text-[10px] font-semibold tracking-[0.28em] text-gold-600 uppercase">Toma's Collection</p>
            <p class="mt-3 max-w-md text-xs leading-relaxed text-slate-500">
              Elegant sarees, salwar kameez, kurtis and modest wear for every woman in Bangladesh.
              Authentic quality, honest prices, friendly service.
            </p>
            <p class="mt-4 text-xs text-slate-500">
              ঢাকা, বাংলাদেশ · +880 1XXX-XXXXXX · hello&#64;Astha.com.bd
            </p>
          </div>

          <div>
            <p class="text-xs font-bold tracking-wider text-slate-900 uppercase">Shop</p>
            <div class="mt-3 flex flex-col gap-2 text-xs font-medium text-slate-600">
              <a routerLink="/products" class="hover:text-brand-600">All Products</a>
              <a routerLink="/cart" class="hover:text-brand-600">Cart</a>
              <a routerLink="/account/orders" class="hover:text-brand-600">Order Tracking</a>
              <a routerLink="/admin" class="hover:text-brand-600">Admin Console</a>
            </div>
          </div>

          <div>
            <p class="text-xs font-bold tracking-wider text-slate-900 uppercase">Payment & Delivery</p>
            <div class="mt-3 flex flex-wrap gap-2 text-[10px] font-semibold">
              <span class="rounded-md border border-slate-200 px-2 py-1 text-slate-600">bKash</span>
              <span class="rounded-md border border-slate-200 px-2 py-1 text-slate-600">Nagad</span>
              <span class="rounded-md border border-slate-200 px-2 py-1 text-slate-600">Rocket</span>
              <span class="rounded-md border border-slate-200 px-2 py-1 text-slate-600">Cash on Delivery</span>
            </div>
            <p class="mt-3 text-[11px] leading-relaxed text-slate-500">
              Inside Dhaka: 24–48 hours<br />
              Outside Dhaka: 2–4 days
            </p>
          </div>
        </div>

        <div class="mt-8 flex flex-col items-center justify-between gap-2 border-t border-slate-100 pt-5 text-[11px] text-slate-400 sm:flex-row">
          <p>© {{ year }} Astha. All rights reserved.</p>
          <p>Made with care in Bangladesh 🇧🇩</p>
        </div>
      </div>
    </footer>
  `,
})
export class FooterComponent {
  protected readonly year = new Date().getFullYear();
}
