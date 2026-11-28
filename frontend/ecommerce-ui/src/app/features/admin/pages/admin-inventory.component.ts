import { Component, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { InventoryAvailability } from '../../../core/models/user-inventory.model';
import { AdminApiService } from '../../../core/services/admin-api.service';
import { ToastStore } from '../../../core/stores/toast.store';
import { StatusBadgeComponent } from '../../../shared/components/status-badge.component';

@Component({
  selector: 'app-admin-inventory',
  standalone: true,
  imports: [ReactiveFormsModule, FormsModule, StatusBadgeComponent],
  template: `
    <div class="space-y-6">
      <!-- Lookup SKU -->
      <section class="card-surface p-6">
        <h1 class="text-xl font-black text-slate-900">Inventory Stock Console</h1>
        <p class="mt-1 text-sm text-slate-500">
          Inspect SKU availability and adjust stock with Redisson lock + optimistic concurrency
        </p>

        <form (ngSubmit)="lookupSku()" class="mt-5 flex flex-wrap gap-3">
          <input
            type="text"
            [(ngModel)]="lookupCode"
            name="lookupSku"
            placeholder="Enter SKU (e.g. SKU-IPHONE-16-BLK)"
            class="input-field max-w-md flex-1"
          />
          <button type="submit" [disabled]="lookingUp()" class="btn-secondary">
            {{ lookingUp() ? 'Checking...' : 'Check Stock' }}
          </button>
        </form>

        @if (availability(); as inv) {
          <div class="mt-5 grid grid-cols-2 gap-4 rounded-2xl border border-slate-200 bg-slate-50 p-4 sm:grid-cols-5">
            <div>
              <p class="text-[11px] font-bold text-slate-500 uppercase">SKU</p>
              <p class="font-mono text-sm font-bold text-slate-900">{{ inv.sku }}</p>
            </div>
            <div>
              <p class="text-[11px] font-bold text-slate-500 uppercase">Warehouse</p>
              <p class="text-sm font-semibold text-slate-900">{{ inv.warehouseCode }}</p>
            </div>
            <div>
              <p class="text-[11px] font-bold text-slate-500 uppercase">Available</p>
              <p class="text-lg font-black text-emerald-700">{{ inv.availableQty }}</p>
            </div>
            <div>
              <p class="text-[11px] font-bold text-slate-500 uppercase">Reserved</p>
              <p class="text-lg font-black text-amber-700">{{ inv.reservedQty }}</p>
            </div>
            <div class="flex items-center">
              <app-status-badge [status]="inv.inStock ? 'IN_STOCK' : 'OUT_OF_STOCK'" />
            </div>
          </div>
        }
      </section>

      <!-- Adjust Stock -->
      <section class="card-surface p-6">
        <h2 class="text-lg font-extrabold text-slate-900">Adjust SKU Stock</h2>
        <form [formGroup]="adjustForm" (ngSubmit)="adjustStock()" class="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label class="label-text" for="adjSku">SKU</label>
            <input id="adjSku" type="text" formControlName="sku" class="input-field" />
          </div>
          <div>
            <label class="label-text" for="adjWarehouse">Warehouse Code</label>
            <input id="adjWarehouse" type="text" formControlName="warehouseCode" placeholder="DEFAULT" class="input-field" />
          </div>
          <div>
            <label class="label-text" for="adjDelta">Delta (+ Restock / - Deduct)</label>
            <input id="adjDelta" type="number" formControlName="delta" class="input-field" />
          </div>
          <div>
            <label class="label-text" for="adjReason">Reason</label>
            <input id="adjReason" type="text" formControlName="reason" placeholder="RESTOCK / CYCLE_COUNT" class="input-field" />
          </div>
          <div class="sm:col-span-2">
            <label class="label-text" for="adjRef">Reference ID (Optional)</label>
            <input id="adjRef" type="text" formControlName="referenceId" placeholder="PO-2026-001" class="input-field" />
          </div>
          <div class="sm:col-span-2">
            <button type="submit" [disabled]="adjustForm.invalid || adjusting()" class="btn-primary">
              {{ adjusting() ? 'Applying...' : 'Apply Stock Adjustment' }}
            </button>
          </div>
        </form>
      </section>
    </div>
  `,
})
export class AdminInventoryComponent {
  private readonly fb = inject(FormBuilder);
  private readonly adminApi = inject(AdminApiService);
  private readonly toastStore = inject(ToastStore);

  protected readonly lookupCode = signal('');
  protected readonly lookingUp = signal(false);
  protected readonly adjusting = signal(false);
  protected readonly availability = signal<InventoryAvailability | null>(null);

  protected readonly adjustForm = this.fb.nonNullable.group({
    sku: ['', [Validators.required]],
    warehouseCode: ['DEFAULT'],
    delta: [25, [Validators.required]],
    reason: ['RESTOCK', [Validators.required]],
    referenceId: [''],
  });

  protected lookupSku(): void {
    const sku = this.lookupCode().trim();
    if (!sku) {
      return;
    }
    this.lookingUp.set(true);
    this.adminApi.getSkuAvailability(sku).subscribe({
      next: (inv) => {
        this.availability.set(inv);
        this.adjustForm.patchValue({ sku: inv.sku, warehouseCode: inv.warehouseCode });
        this.lookingUp.set(false);
      },
      error: () => this.lookingUp.set(false),
    });
  }

  protected adjustStock(): void {
    if (this.adjustForm.invalid || this.adjusting()) {
      return;
    }
    this.adjusting.set(true);
    const val = this.adjustForm.getRawValue();
    this.adminApi
      .adjustInventory({
        sku: val.sku.trim(),
        warehouseCode: val.warehouseCode.trim() || null,
        delta: Number(val.delta),
        reason: val.reason.trim(),
        referenceId: val.referenceId.trim() || null,
      })
      .subscribe({
        next: (res) => {
          this.availability.set(res);
          this.adjusting.set(false);
          this.toastStore.success(
            'Stock Adjusted',
            `${res.sku}: available=${res.availableQty}, inStock=${res.inStock}`
          );
        },
        error: () => this.adjusting.set(false),
      });
  }
}
