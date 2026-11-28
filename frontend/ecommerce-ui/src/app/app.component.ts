import { Component, OnInit, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { CartStore } from './core/stores/cart.store';
import { CartDrawerComponent } from './shared/components/cart-drawer.component';
import { FooterComponent } from './shared/components/footer.component';
import { NavbarComponent } from './shared/components/navbar.component';
import { ToastContainerComponent } from './shared/components/toast-container.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [
    RouterOutlet,
    NavbarComponent,
    FooterComponent,
    CartDrawerComponent,
    ToastContainerComponent,
  ],
  template: `
    <div class="flex min-h-screen flex-col">
      <app-navbar />
      <main class="flex-1">
        <router-outlet />
      </main>
      <app-footer />
      <app-cart-drawer />
      <app-toast-container />
    </div>
  `,
})
export class App implements OnInit {
  private readonly cartStore = inject(CartStore);

  ngOnInit(): void {
    this.cartStore.loadCart(true).subscribe();
  }
}
