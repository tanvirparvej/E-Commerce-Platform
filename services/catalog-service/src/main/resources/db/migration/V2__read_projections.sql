CREATE TABLE product_read_view (
    product_id      UUID PRIMARY KEY,
    slug            VARCHAR(220) NOT NULL UNIQUE,
    name            VARCHAR(255) NOT NULL,
    description     TEXT,
    category_id     UUID,
    category_path   VARCHAR(500) NOT NULL,
    brand_id        UUID,
    brand_name      VARCHAR(150),
    min_price_cents BIGINT NOT NULL,
    max_price_cents BIGINT NOT NULL,
    currency        VARCHAR(3) NOT NULL DEFAULT 'USD',
    primary_image   VARCHAR(1000),
    in_stock        BOOLEAN NOT NULL DEFAULT TRUE,
    status          VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    attributes_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    variants_json   JSONB NOT NULL DEFAULT '[]'::jsonb,
    images_json     JSONB NOT NULL DEFAULT '[]'::jsonb,
    search_vector   TSVECTOR NOT NULL,
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_product_read_search_vector ON product_read_view USING GIN (search_vector);
CREATE INDEX idx_product_read_category_path ON product_read_view (category_path);
CREATE INDEX idx_product_read_brand_name ON product_read_view (brand_name);
CREATE INDEX idx_product_read_price ON product_read_view (min_price_cents, max_price_cents);
CREATE INDEX idx_product_read_status ON product_read_view (status);

CREATE TABLE sku_read_view (
    sku          VARCHAR(100) PRIMARY KEY,
    variant_id   UUID NOT NULL UNIQUE,
    product_id   UUID NOT NULL,
    product_name VARCHAR(255) NOT NULL,
    slug         VARCHAR(220) NOT NULL,
    price_cents  BIGINT NOT NULL,
    currency     VARCHAR(3) NOT NULL DEFAULT 'USD',
    image_url    VARCHAR(1000),
    in_stock     BOOLEAN NOT NULL DEFAULT TRUE,
    active       BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_sku_read_product_id ON sku_read_view (product_id);
