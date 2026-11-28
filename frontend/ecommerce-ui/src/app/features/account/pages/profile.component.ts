import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { UserProfile } from '../../../core/models/user-inventory.model';
import { UserApiService } from '../../../core/services/user-api.service';
import { ToastStore } from '../../../core/stores/toast.store';

@Component({
  selector: 'app-profile-page',
  standalone: true,
  imports: [ReactiveFormsModule],
  template: `
    <div class="card-surface p-6 sm:p-8">
      <h1 class="text-xl font-black text-slate-900">My Profile</h1>
      <p class="mt-1 text-sm text-slate-500">Auto-provisioned via Kafka UserRegisteredEvent</p>

      @if (loading()) {
        <div class="mt-6 h-48 animate-pulse rounded-2xl bg-slate-100"></div>
      } @else {
        <form [formGroup]="form" (ngSubmit)="save()" class="mt-6 grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div class="sm:col-span-2">
            <label class="label-text" for="profileEmail">Email Address</label>
            <input id="profileEmail" type="email" [value]="profile()?.email || ''" disabled class="input-field" />
          </div>

          <div>
            <label class="label-text" for="pFirstName">First Name</label>
            <input id="pFirstName" type="text" formControlName="firstName" class="input-field" />
          </div>

          <div>
            <label class="label-text" for="pLastName">Last Name</label>
            <input id="pLastName" type="text" formControlName="lastName" class="input-field" />
          </div>

          <div>
            <label class="label-text" for="pPhone">Phone</label>
            <input id="pPhone" type="text" formControlName="phone" class="input-field" />
          </div>

          <div>
            <label class="label-text" for="pAvatar">Avatar URL</label>
            <input id="pAvatar" type="url" formControlName="avatarUrl" class="input-field" />
          </div>

          <div class="pt-2 sm:col-span-2">
            <button type="submit" [disabled]="saving()" class="btn-primary">
              {{ saving() ? 'Saving...' : 'Save Changes' }}
            </button>
          </div>
        </form>
      }
    </div>
  `,
})
export class ProfileComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly userApi = inject(UserApiService);
  private readonly toastStore = inject(ToastStore);

  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly profile = signal<UserProfile | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    firstName: ['', [Validators.maxLength(100)]],
    lastName: ['', [Validators.maxLength(100)]],
    phone: ['', [Validators.maxLength(30)]],
    avatarUrl: ['', [Validators.maxLength(500)]],
  });

  ngOnInit(): void {
    this.userApi.getMyProfile().subscribe({
      next: (p) => {
        this.profile.set(p);
        this.form.patchValue({
          firstName: p.firstName ?? '',
          lastName: p.lastName ?? '',
          phone: p.phone ?? '',
          avatarUrl: p.avatarUrl ?? '',
        });
        this.loading.set(false);
      },
      error: () => {
        this.loading.set(false);
      },
    });
  }

  protected save(): void {
    if (this.saving()) {
      return;
    }
    this.saving.set(true);
    const val = this.form.getRawValue();
    this.userApi
      .updateMyProfile({
        firstName: val.firstName.trim() || null,
        lastName: val.lastName.trim() || null,
        phone: val.phone.trim() || null,
        avatarUrl: val.avatarUrl.trim() || null,
      })
      .subscribe({
        next: (updated) => {
          this.profile.set(updated);
          this.saving.set(false);
          this.toastStore.success('Profile Updated', 'Your customer profile has been saved.');
        },
        error: () => {
          this.saving.set(false);
        },
      });
  }
}
