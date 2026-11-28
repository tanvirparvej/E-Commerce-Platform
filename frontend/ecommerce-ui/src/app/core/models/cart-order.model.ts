import { Address } from './user-inventory.model';

export interface CartItem {
  sku: string;
  productId: string;
  productName: string;
  unitPriceCents: number;
  currency: string;
  quantity: number;
  lineTotalCents: number;
  imageUrl?: string | null;
  addedAt?: string;
}

export interface CartResponse {
  ownerId: string;
  ownerType: string;
  items: CartItem[];
  itemCount: number;
  totalQuantity: number;
  subtotalCents: number;
  currency: string;
  updatedAt: string;
}

export interface CheckoutItem {
  sku: string;
  productId: string;
  productName: string;
  unitPriceCents: number;
  currency: string;
  quantity: number;
  lineTotalCents: number;
  imageUrl?: string | null;
  inStock: boolean;
  availableQty?: number | null;
}

export interface StockWarning {
  sku: string;
  productName: string;
  requestedQty: number;
  availableQty: number;
  message: string;
}

export interface CheckoutSummary {
  items: CheckoutItem[];
  itemCount: number;
  totalQuantity: number;
  subtotalCents: number;
  currency: string;
  addresses: Address[];
  defaultAddress?: Address | null;
  addressesAvailable: boolean;
  inventoryAvailable: boolean;
  hasStockWarnings: boolean;
  stockWarnings: StockWarning[];
  canCheckout: boolean;
}

export interface ShippingAddress {
  recipientName: string;
  line1: string;
  line2?: string | null;
  city: string;
  state: string;
  postalCode: string;
  country: string;
  phone?: string | null;
}

export interface OrderItemRequest {
  sku: string;
  quantity: number;
}

export interface CreateOrderRequest {
  items: OrderItemRequest[];
  shippingAddress: ShippingAddress;
  currency?: string;
}

export type OrderStatus =
  | 'PENDING'
  | 'INVENTORY_RESERVED'
  | 'CONFIRMED'
  | 'SHIPPED'
  | 'DELIVERED'
  | 'CANCELLED'
  | 'CANCELLED_OUT_OF_STOCK'
  | 'CANCELLED_PAYMENT_FAILED';

export interface OrderItem {
  sku: string;
  productName: string;
  unitPriceCents: number;
  quantity: number;
  lineTotalCents: number;
}

export interface OrderResponse {
  orderId: string;
  orderNumber: string;
  userId: string;
  status: OrderStatus;
  subtotalCents: number;
  taxCents: number;
  shippingCents: number;
  discountCents: number;
  totalCents: number;
  currency: string;
  items: OrderItem[];
  createdAt: string;
}

export interface OrderSummary {
  orderId: string;
  orderNumber: string;
  userId: string;
  status: OrderStatus;
  itemCount: number;
  totalCents: number;
  primaryItemName?: string | null;
  primaryItemImage?: string | null;
  trackingNumber?: string | null;
  createdAt: string;
}

export interface OrderDetail {
  orderId: string;
  orderNumber: string;
  userId: string;
  status: OrderStatus;
  subtotalCents: number;
  taxCents: number;
  shippingCents: number;
  discountCents: number;
  totalCents: number;
  currency: string;
  shippingAddress: ShippingAddress;
  items: OrderItem[];
  failureReason?: string | null;
  sagaStep?: string | null;
  trackingNumber?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface PaymentSummary {
  id: string;
  orderId: string;
  amountCents: number;
  currency: string;
  provider: string;
  providerTxId?: string | null;
  status: string;
  failureReason?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ShipmentEvent {
  status: string;
  location?: string | null;
  description?: string | null;
  occurredAt: string;
}

export interface ShipmentSummary {
  id: string;
  orderId: string;
  carrier: string;
  trackingNumber: string;
  status: string;
  shippedAt?: string | null;
  deliveredAt?: string | null;
  events: ShipmentEvent[];
}

export interface OrderDetailBff extends OrderDetail {
  payment?: PaymentSummary | null;
  paymentAvailable: boolean;
  shipment?: ShipmentSummary | null;
  shippingAvailable: boolean;
}
