import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { catchError, of } from 'rxjs';
import { InAppNotification } from '../../../core/models/user-inventory.model';
import { UserApiService } from '../../../core/services/user-api.service';

@Component({
  selector: 'app-notifications-page',
  standalone: true,
  imports: [DatePipe],
  template: `
    <div class="card-surface p-6">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-xl font-black text-slate-900">In-App Notifications</h1>
          <p class="mt-1 text-sm text-slate-500">Order, payment, and shipment alerts from notification-service</p>
        </div>
        <button type="button" (click)="load()" class="btn-secondary py-2">Refresh</button>
      </div>

      @if (loading()) {
        <div class="mt-6 space-y-3">
          <div class="h-16 animate-pulse rounded-2xl bg-slate-100"></div>
          <div class="h-16 animate-pulse rounded-2xl bg-slate-100"></div>
        </div>
      } @else if (serviceUnavailable()) {
        <div class="mt-6 rounded-2xl border border-amber-200 bg-amber-50 p-5 text-sm text-amber-900">
          <p class="font-bold">Notification Feed Unavailable</p>
          <p class="mt-1 text-xs text-amber-800">
            <code>notification-service</code> is not currently reachable via the gateway. Notifications will appear here once Phase 3 services are running.
          </p>
        </div>
      } @else if (notifications().length === 0) {
        <p class="mt-8 text-center text-sm text-slate-500">You have no notifications yet.</p>
      } @else {
        <ul class="mt-6 space-y-3">
          @for (item of notifications(); track item.id) {
            <li
              class="rounded-2xl border p-4 transition"
              [class]="item.readAt ? 'border-slate-200 bg-white' : 'border-indigo-200 bg-indigo-50/40'"
            >
              <div class="flex items-start justify-between gap-4">
                <div>
                  <div class="flex items-center gap-2">
                    <h2 class="text-sm font-bold text-slate-900">{{ item.subject }}</h2>
                    @if (!item.readAt) {
                      <span class="rounded-full bg-indigo-600 px-2 py-0.5 text-[10px] font-bold text-white">NEW</span>
                    }
                  </div>
                  <p class="mt-1 text-xs leading-relaxed text-slate-600">{{ item.body }}</p>
                  <p class="mt-2 text-[11px] text-slate-400">{{ item.createdAt | date : 'medium' }}</p>
                </div>

                @if (!item.readAt) {
                  <button
                    type="button"
                    (click)="markRead(item.id)"
                    class="shrink-0 rounded-lg border border-slate-200 bg-white px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                  >
                    Mark Read
                  </button>
                }
              </div>
            </li>
          }
        </ul>
      }
    </div>
  `,
})
export class NotificationsComponent implements OnInit {
  private readonly userApi = inject(UserApiService);

  protected readonly loading = signal(true);
  protected readonly serviceUnavailable = signal(false);
  protected readonly notifications = signal<InAppNotification[]>([]);

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.serviceUnavailable.set(false);
    this.userApi
      .listMyNotifications(0, 20)
      .pipe(
        catchError(() => {
          this.serviceUnavailable.set(true);
          return of([]);
        })
      )
      .subscribe((res) => {
        const list = Array.isArray(res) ? res : (res.items ?? []);
        this.notifications.set(list);
        this.loading.set(false);
      });
  }

  protected markRead(id: string): void {
    this.userApi.markNotificationRead(id).subscribe(() => {
      this.notifications.update((list) =>
        list.map((n) => (n.id === id ? { ...n, readAt: new Date().toISOString() } : n))
      );
    });
  }
}
