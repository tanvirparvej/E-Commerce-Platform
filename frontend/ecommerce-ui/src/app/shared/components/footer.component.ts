import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-footer',
  standalone: true,
  imports: [RouterLink],
  template: `
    <footer class="mt-16 border-t border-slate-200 bg-white">
      <div class="mx-auto flex max-w-7xl flex-col gap-6 px-4 py-8 sm:flex-row sm:items-center sm:justify-between sm:px-6 lg:px-8">
        <div>
          <p class="text-sm font-bold text-slate-900">NovaCart Enterprise Platform</p>
          <p class="mt-1 text-xs text-slate-500">
            Microservices Storefront & Admin Portal • CQRS + Event-Driven Saga Architecture
          </p>
        </div>
        <div class="flex flex-wrap items-center gap-5 text-xs font-medium text-slate-600">
          <a routerLink="/products" class="hover:text-indigo-600">Catalog</a>
          <a routerLink="/cart" class="hover:text-indigo-600">Cart</a>
          <a routerLink="/account/orders" class="hover:text-indigo-600">Order Tracking</a>
          <a routerLink="/admin" class="hover:text-indigo-600">Admin Console</a>
        </div>
      </div>
    </footer>
  `,
})
export class FooterComponent {}
