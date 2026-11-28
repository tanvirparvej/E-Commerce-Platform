export interface UserProfile {
  userId: string;
  email: string;
  firstName?: string | null;
  lastName?: string | null;
  phone?: string | null;
  avatarUrl?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface UpdateProfileRequest {
  firstName?: string | null;
  lastName?: string | null;
  phone?: string | null;
  avatarUrl?: string | null;
}

export interface Address {
  id: string;
  userId: string;
  label: string;
  recipientName: string;
  line1: string;
  line2?: string | null;
  city: string;
  state?: string | null;
  postalCode: string;
  country: string;
  isDefault: boolean;
  createdAt: string;
}

export interface AddressRequest {
  label: string;
  recipientName: string;
  line1: string;
  line2?: string | null;
  city: string;
  state?: string | null;
  postalCode: string;
  country: string;
  isDefault: boolean;
}

export interface InventoryAvailability {
  sku: string;
  warehouseCode: string;
  availableQty: number;
  reservedQty: number;
  inStock: boolean;
}

export interface AdjustInventoryRequest {
  sku: string;
  warehouseCode?: string | null;
  delta: number;
  reason: string;
  referenceId?: string | null;
}

export interface InventoryAdjustmentResponse extends InventoryAvailability {
  delta: number;
  reason: string;
  referenceId?: string | null;
}

export interface InAppNotification {
  id: string;
  userId?: string;
  channel: string;
  templateCode?: string;
  subject: string;
  body: string;
  status: string;
  readAt?: string | null;
  createdAt: string;
}

export type ShipmentStatus = 'LABEL_CREATED' | 'IN_TRANSIT' | 'OUT_FOR_DELIVERY' | 'DELIVERED';

export interface UpdateShipmentStatusRequest {
  status: ShipmentStatus;
  location?: string | null;
  description?: string | null;
}
