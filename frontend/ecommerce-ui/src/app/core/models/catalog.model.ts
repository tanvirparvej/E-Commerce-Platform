export interface CategoryNode {
  id: string;
  name: string;
  slug: string;
  path: string;
  sortOrder: number;
  children: CategoryNode[];
}

export interface ProductCard {
  productId: string;
  slug: string;
  name: string;
  categoryPath: string;
  brandName?: string | null;
  minPriceCents: number;
  maxPriceCents: number;
  currency: string;
  primaryImage?: string | null;
  inStock: boolean;
}

export interface ImageSummary {
  imageId?: string;
  url: string;
  altText?: string | null;
  sortOrder: number;
  primary: boolean;
}

export interface VariantSummary {
  variantId: string;
  sku: string;
  title?: string | null;
  priceCents: number;
  currency: string;
  attributes: Record<string, unknown>;
  status: string;
}

export interface VariantStock extends VariantSummary {
  inStock: boolean;
  availableQty?: number | null;
}

export interface ProductDetail {
  productId: string;
  slug: string;
  name: string;
  description?: string | null;
  categoryPath: string;
  brandName?: string | null;
  minPriceCents: number;
  maxPriceCents: number;
  currency: string;
  primaryImage?: string | null;
  inStock: boolean;
  attributes: Record<string, unknown>;
  variants: VariantSummary[];
  images: ImageSummary[];
}

export interface ProductDetailBff {
  productId: string;
  slug: string;
  name: string;
  description?: string | null;
  categoryPath: string;
  brandName?: string | null;
  minPriceCents: number;
  maxPriceCents: number;
  currency: string;
  primaryImage?: string | null;
  inStock: boolean;
  inventoryAvailable: boolean;
  attributes: Record<string, unknown>;
  variants: VariantStock[];
  images: ImageSummary[];
}

export interface StorefrontHome {
  categories: CategoryNode[];
  featuredProducts: ProductCard[];
  cartItemCount: number;
  cartTotalQuantity: number;
  cartAvailable: boolean;
}

export interface CreateCategoryRequest {
  name: string;
  slug: string;
  parentId?: string | null;
  description?: string | null;
  sortOrder?: number;
}

export interface UpdateCategoryRequest extends CreateCategoryRequest {
  active?: boolean;
}

export interface CreateVariantRequest {
  sku: string;
  title?: string | null;
  priceCents: number;
  currency?: string;
  attributes?: Record<string, unknown>;
  status?: string;
}

export interface UpdateVariantRequest {
  title?: string | null;
  priceCents: number;
  currency?: string;
  attributes?: Record<string, unknown>;
  status?: string;
}

export interface ProductImageRequest {
  url: string;
  altText?: string | null;
  sortOrder: number;
  primary: boolean;
}

export interface CreateProductRequest {
  name: string;
  slug: string;
  description?: string | null;
  categoryId: string;
  brandId?: string | null;
  status?: string;
  variants: CreateVariantRequest[];
  images?: ProductImageRequest[];
}

export interface UpdateProductRequest {
  name: string;
  slug: string;
  description?: string | null;
  categoryId: string;
  brandId?: string | null;
  status?: string;
  images?: ProductImageRequest[];
}

export interface VariantWriteResponse {
  id: string;
  sku: string;
  title?: string | null;
  priceCents: number;
  currency: string;
  status: string;
}

export interface ProductWriteResponse {
  id: string;
  name: string;
  slug: string;
  categoryId: string;
  brandId?: string | null;
  status: string;
  variants: VariantWriteResponse[];
  updatedAt: string;
}
