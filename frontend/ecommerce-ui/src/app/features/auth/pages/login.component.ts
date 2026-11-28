import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { switchMap } from 'rxjs';
import { AuthStore } from '../../../core/stores/auth.store';
import { CartStore } from '../../../core/stores/cart.store';
import { ToastStore } from '../../../core/stores/toast.store';

@Component({
  selector: 'app-login-page',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <div class="mx-auto flex min-h-[75vh] max-w-md items-center px-4 py-12">
      <div class="card-surface w-full p-8">
        <div class="text-center">
          <span class="inline-flex h-11 w-11 items-center justify-center rounded-2xl bg-indigo-600 text-sm font-black text-white">
            NC
          </span>
          <h1 class="mt-4 text-2xl font-black text-slate-900">Welcome back</h1>
          <p class="mt-1 text-sm text-slate-500">Sign in to manage orders, addresses, and checkout</p>
        </div>

        <form [formGroup]="form" (ngSubmit)="submit()" class="mt-7 space-y-4">
          <div>
            <label class="label-text" for="loginEmail">Email</label>
            <input
              id="loginEmail"
              type="email"
              formControlName="email"
              placeholder="you@example.com"
              class="input-field"
            />
          </div>

          <div>
            <label class="label-text" for="loginPassword">Password</label>
            <input
              id="loginPassword"
              type="password"
              formControlName="password"
              placeholder="••••••••"
              class="input-field"
            />
          </div>

          <button
            type="submit"
            [disabled]="form.invalid || submitting()"
            class="btn-primary w-full py-3"
          >
            {{ submitting() ? 'Signing in...' : 'Sign In' }}
          </button>
        </form>

        <p class="mt-6 text-center text-sm text-slate-600">
          Don't have an account?
          <a routerLink="/auth/register" class="font-semibold text-indigo-600 hover:text-indigo-700">
            Create one
          </a>
        </p>
      </div>
    </div>
  `,
})
export class LoginComponent {
  private readonly fb = inject(FormBuilder);
  private readonly authStore = inject(AuthStore);
  private readonly cartStore = inject(CartStore);
  private readonly toastStore = inject(ToastStore);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly submitting = signal(false);

  protected readonly form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(6)]],
  });

  protected submit(): void {
    if (this.form.invalid || this.submitting()) {
      return;
    }

    this.submitting.set(true);
    const { email, password } = this.form.getRawValue();

    this.authStore
      .login({ email, password })
      .pipe(switchMap(() => this.cartStore.mergeGuestCartOnLogin()))
      .subscribe({
        next: () => {
          this.submitting.set(false);
          this.toastStore.success('Signed In', `Welcome back, ${email}`);
          const returnUrl = this.route.snapshot.queryParamMap.get('returnUrl') || '/';
          void this.router.navigateByUrl(returnUrl);
        },
        error: () => {
          this.submitting.set(false);
        },
      });
  }
}
