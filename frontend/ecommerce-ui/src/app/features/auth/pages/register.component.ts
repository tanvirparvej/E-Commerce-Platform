import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { switchMap } from 'rxjs';
import { AuthStore } from '../../../core/stores/auth.store';
import { CartStore } from '../../../core/stores/cart.store';
import { ToastStore } from '../../../core/stores/toast.store';

@Component({
  selector: 'app-register-page',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <div class="mx-auto flex min-h-[75vh] max-w-md items-center px-4 py-12">
      <div class="card-surface w-full p-8">
        <div class="text-center">
          <span class="inline-flex h-11 w-11 items-center justify-center rounded-2xl bg-indigo-600 text-sm font-black text-white">
            NC
          </span>
          <h1 class="mt-4 text-2xl font-black text-slate-900">Create your account</h1>
          <p class="mt-1 text-sm text-slate-500">Your guest cart automatically merges on signup</p>
        </div>

        <form [formGroup]="form" (ngSubmit)="submit()" class="mt-7 space-y-4">
          <div class="grid grid-cols-2 gap-3">
            <div>
              <label class="label-text" for="firstName">First Name</label>
              <input id="firstName" type="text" formControlName="firstName" placeholder="Alex" class="input-field" />
            </div>
            <div>
              <label class="label-text" for="lastName">Last Name</label>
              <input id="lastName" type="text" formControlName="lastName" placeholder="Rivera" class="input-field" />
            </div>
          </div>

          <div>
            <label class="label-text" for="regEmail">Email</label>
            <input
              id="regEmail"
              type="email"
              formControlName="email"
              placeholder="alex@example.com"
              class="input-field"
            />
          </div>

          <div>
            <label class="label-text" for="regPassword">Password (min 8 chars)</label>
            <input
              id="regPassword"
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
            {{ submitting() ? 'Creating account...' : 'Create Account' }}
          </button>
        </form>

        <p class="mt-6 text-center text-sm text-slate-600">
          Already have an account?
          <a routerLink="/auth/login" class="font-semibold text-indigo-600 hover:text-indigo-700">Sign in</a>
        </p>
      </div>
    </div>
  `,
})
export class RegisterComponent {
  private readonly fb = inject(FormBuilder);
  private readonly authStore = inject(AuthStore);
  private readonly cartStore = inject(CartStore);
  private readonly toastStore = inject(ToastStore);
  private readonly router = inject(Router);

  protected readonly submitting = signal(false);

  protected readonly form = this.fb.nonNullable.group({
    firstName: ['', [Validators.maxLength(100)]],
    lastName: ['', [Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(255)]],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(100)]],
  });

  protected submit(): void {
    if (this.form.invalid || this.submitting()) {
      return;
    }

    this.submitting.set(true);
    const value = this.form.getRawValue();

    this.authStore
      .register(value)
      .pipe(switchMap(() => this.cartStore.mergeGuestCartOnLogin()))
      .subscribe({
        next: () => {
          this.submitting.set(false);
          this.toastStore.success('Account Created', 'Welcome to NovaCart!');
          void this.router.navigateByUrl('/');
        },
        error: () => {
          this.submitting.set(false);
        },
      });
  }
}
