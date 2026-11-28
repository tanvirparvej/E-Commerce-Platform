import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Address } from '../../../core/models/user-inventory.model';
import { UserApiService } from '../../../core/services/user-api.service';
import { ToastStore } from '../../../core/stores/toast.store';

@Component({
  selector: 'app-addresses-page',
  standalone: true,
  imports: [ReactiveFormsModule],
  template: `
    <div class="space-y-6">
      <div class="card-surface p-6">
        <div class="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h1 class="text-xl font-black text-slate-900">Address Book</h1>
            <p class="mt-1 text-sm text-slate-500">Manage saved shipping destinations for checkout</p>
          </div>
          <button type="button" (click)="startNew()" class="btn-primary">
            + Add Address
          </button>
        </div>

        @if (loading()) {
          <div class="mt-6 grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div class="h-32 animate-pulse rounded-2xl bg-slate-100"></div>
            <div class="h-32 animate-pulse rounded-2xl bg-slate-100"></div>
          </div>
        } @else if (addresses().length === 0) {
          <p class="mt-6 text-sm text-slate-500">No saved addresses yet.</p>
        } @else {
          <div class="mt-6 grid grid-cols-1 gap-4 sm:grid-cols-2">
            @for (addr of addresses(); track addr.id) {
              <div class="rounded-2xl border border-slate-200 p-4">
                <div class="flex items-center justify-between">
                  <span class="text-sm font-bold text-slate-900">{{ addr.label }}</span>
                  @if (addr.isDefault) {
                    <span class="rounded-full bg-emerald-100 px-2.5 py-0.5 text-[10px] font-bold text-emerald-700">
                      DEFAULT
                    </span>
                  }
                </div>
                <p class="mt-1 text-xs font-semibold text-slate-700">{{ addr.recipientName }}</p>
                <p class="mt-0.5 text-xs text-slate-500">
                  {{ addr.line1 }}{{ addr.line2 ? ', ' + addr.line2 : '' }}
                </p>
                <p class="text-xs text-slate-500">
                  {{ addr.city }}, {{ addr.state }} {{ addr.postalCode }}, {{ addr.country }}
                </p>
                <div class="mt-4 flex gap-3 text-xs font-semibold">
                  <button type="button" (click)="editAddress(addr)" class="text-indigo-600 hover:text-indigo-700">
                    Edit
                  </button>
                  <button type="button" (click)="deleteAddress(addr.id)" class="text-rose-600 hover:text-rose-700">
                    Delete
                  </button>
                </div>
              </div>
            }
          </div>
        }
      </div>

      @if (showForm()) {
        <div class="card-surface p-6">
          <h2 class="text-lg font-extrabold text-slate-900">
            {{ editingId() ? 'Edit Address' : 'New Address' }}
          </h2>
          <form [formGroup]="form" (ngSubmit)="saveAddress()" class="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label class="label-text" for="addrLabel">Label</label>
              <input id="addrLabel" type="text" formControlName="label" placeholder="Home / Office" class="input-field" />
            </div>
            <div>
              <label class="label-text" for="addrRecipient">Recipient Name</label>
              <input id="addrRecipient" type="text" formControlName="recipientName" class="input-field" />
            </div>
            <div class="sm:col-span-2">
              <label class="label-text" for="addrLine1">Address Line 1</label>
              <input id="addrLine1" type="text" formControlName="line1" class="input-field" />
            </div>
            <div class="sm:col-span-2">
              <label class="label-text" for="addrLine2">Address Line 2</label>
              <input id="addrLine2" type="text" formControlName="line2" class="input-field" />
            </div>
            <div>
              <label class="label-text" for="addrCity">City</label>
              <input id="addrCity" type="text" formControlName="city" class="input-field" />
            </div>
            <div>
              <label class="label-text" for="addrState">State</label>
              <input id="addrState" type="text" formControlName="state" class="input-field" />
            </div>
            <div>
              <label class="label-text" for="addrZip">Postal Code</label>
              <input id="addrZip" type="text" formControlName="postalCode" class="input-field" />
            </div>
            <div>
              <label class="label-text" for="addrCountry">Country</label>
              <input id="addrCountry" type="text" formControlName="country" class="input-field" />
            </div>
            <div class="flex items-center gap-2 sm:col-span-2">
              <input id="addrDefault" type="checkbox" formControlName="isDefault" class="h-4 w-4 rounded border-slate-300" />
              <label for="addrDefault" class="text-sm font-medium text-slate-700">Set as default address</label>
            </div>
            <div class="flex gap-3 sm:col-span-2">
              <button type="submit" [disabled]="form.invalid || saving()" class="btn-primary">
                {{ saving() ? 'Saving...' : 'Save Address' }}
              </button>
              <button type="button" (click)="showForm.set(false)" class="btn-secondary">Cancel</button>
            </div>
          </form>
        </div>
      }
    </div>
  `,
})
export class AddressesComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly userApi = inject(UserApiService);
  private readonly toastStore = inject(ToastStore);

  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly showForm = signal(false);
  protected readonly editingId = signal<string | null>(null);
  protected readonly addresses = signal<Address[]>([]);

  protected readonly form = this.fb.nonNullable.group({
    label: ['', [Validators.required, Validators.maxLength(60)]],
    recipientName: ['', [Validators.required, Validators.maxLength(150)]],
    line1: ['', [Validators.required, Validators.maxLength(255)]],
    line2: ['', [Validators.maxLength(255)]],
    city: ['', [Validators.required, Validators.maxLength(100)]],
    state: ['', [Validators.maxLength(100)]],
    postalCode: ['', [Validators.required, Validators.maxLength(30)]],
    country: ['US', [Validators.required, Validators.maxLength(100)]],
    isDefault: [false],
  });

  ngOnInit(): void {
    this.loadAddresses();
  }

  protected loadAddresses(): void {
    this.loading.set(true);
    this.userApi.listMyAddresses().subscribe({
      next: (list) => {
        this.addresses.set(list);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  protected startNew(): void {
    this.editingId.set(null);
    this.form.reset({
      label: '',
      recipientName: '',
      line1: '',
      line2: '',
      city: '',
      state: '',
      postalCode: '',
      country: 'US',
      isDefault: this.addresses().length === 0,
    });
    this.showForm.set(true);
  }

  protected editAddress(addr: Address): void {
    this.editingId.set(addr.id);
    this.form.patchValue({
      label: addr.label,
      recipientName: addr.recipientName,
      line1: addr.line1,
      line2: addr.line2 ?? '',
      city: addr.city,
      state: addr.state ?? '',
      postalCode: addr.postalCode,
      country: addr.country,
      isDefault: addr.isDefault,
    });
    this.showForm.set(true);
  }

  protected saveAddress(): void {
    if (this.form.invalid || this.saving()) {
      return;
    }
    this.saving.set(true);
    const val = this.form.getRawValue();
    const payload = {
      label: val.label.trim(),
      recipientName: val.recipientName.trim(),
      line1: val.line1.trim(),
      line2: val.line2.trim() || null,
      city: val.city.trim(),
      state: val.state.trim() || null,
      postalCode: val.postalCode.trim(),
      country: val.country.trim(),
      isDefault: val.isDefault,
    };

    const id = this.editingId();
    const req$ = id ? this.userApi.updateAddress(id, payload) : this.userApi.addAddress(payload);

    req$.subscribe({
      next: () => {
        this.saving.set(false);
        this.showForm.set(false);
        this.toastStore.success('Address Saved', 'Your address book has been updated.');
        this.loadAddresses();
      },
      error: () => this.saving.set(false),
    });
  }

  protected deleteAddress(id: string): void {
    this.userApi.deleteAddress(id).subscribe(() => {
      this.toastStore.info('Address Removed', 'The address was deleted.');
      this.loadAddresses();
    });
  }
}
