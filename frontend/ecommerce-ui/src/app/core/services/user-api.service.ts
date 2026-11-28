import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { SKIP_ERROR_TOAST } from '../interceptors/http-context';
import { ApiResponse, PageResponse } from '../models/api.model';
import {
  Address,
  AddressRequest,
  InAppNotification,
  UpdateProfileRequest,
  UserProfile,
} from '../models/user-inventory.model';

@Injectable({ providedIn: 'root' })
export class UserApiService {
  private readonly http = inject(HttpClient);

  getMyProfile(): Observable<UserProfile> {
    return this.http
      .get<ApiResponse<UserProfile>>('/api/v1/users/me')
      .pipe(map((res) => res.data));
  }

  updateMyProfile(payload: UpdateProfileRequest): Observable<UserProfile> {
    return this.http
      .put<ApiResponse<UserProfile>>('/api/v1/users/me', payload)
      .pipe(map((res) => res.data));
  }

  listMyAddresses(): Observable<Address[]> {
    return this.http
      .get<ApiResponse<Address[]>>('/api/v1/users/me/addresses')
      .pipe(map((res) => res.data));
  }

  addAddress(payload: AddressRequest): Observable<Address> {
    return this.http
      .post<ApiResponse<Address>>('/api/v1/users/me/addresses', payload)
      .pipe(map((res) => res.data));
  }

  updateAddress(id: string, payload: AddressRequest): Observable<Address> {
    return this.http
      .put<ApiResponse<Address>>(`/api/v1/users/me/addresses/${encodeURIComponent(id)}`, payload)
      .pipe(map((res) => res.data));
  }

  deleteAddress(id: string): Observable<void> {
    return this.http
      .delete<ApiResponse<void>>(`/api/v1/users/me/addresses/${encodeURIComponent(id)}`)
      .pipe(map(() => void 0));
  }

  listMyNotifications(page = 0, size = 20): Observable<PageResponse<InAppNotification> | InAppNotification[]> {
    const params = new HttpParams().set('page', String(page)).set('size', String(size));
    return this.http
      .get<ApiResponse<PageResponse<InAppNotification> | InAppNotification[]>>('/api/v1/notifications/me', {
        params,
        context: new HttpContext().set(SKIP_ERROR_TOAST, true),
      })
      .pipe(map((res) => res.data));
  }

  markNotificationRead(id: string): Observable<void> {
    return this.http
      .patch<ApiResponse<void>>(`/api/v1/notifications/${encodeURIComponent(id)}/read`, {})
      .pipe(map(() => void 0));
  }
}
