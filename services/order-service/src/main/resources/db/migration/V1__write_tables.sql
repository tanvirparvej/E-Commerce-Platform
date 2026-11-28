CREATE TABLE orders (
    id                    UUID         PRIMARY KEY,
    order_number          VARCHAR(40)  NOT NULL UNIQUE,
    user_id               UUID         NOT NULL,
    status                VARCHAR(40)  NOT NULL,
    subtotal_cents        BIGINT       NOT NULL,
    tax_cents             BIGINT       NOT NULL DEFAULT 0,
    shipping_cents        BIGINT       NOT NULL DEFAULT 0,
    discount_cents        BIGINT       NOT NULL DEFAULT 0,
    total_cents           BIGINT       NOT NULL,
    currency              VARCHAR(10)  NOT NULL DEFAULT 'USD',
    shipping_address_json JSONB        NOT NULL,
    idempotency_key       VARCHAR(128) NOT NULL UNIQUE,
    failure_reason        VARCHAR(500),
    version               BIGINT       NOT NULL DEFAULT 0,
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_orders_user_id ON orders (user_id, created_at DESC);

CREATE TABLE order_items (
    id               UUID         PRIMARY KEY,
    order_id         UUID         NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    sku              VARCHAR(100) NOT NULL,
    product_name     VARCHAR(255) NOT NULL,
    unit_price_cents BIGINT       NOT NULL,
    quantity         INT          NOT NULL CHECK (quantity > 0),
    line_total_cents BIGINT       NOT NULL
);

CREATE INDEX idx_order_items_order_id ON order_items (order_id);

CREATE TABLE order_saga_state (
    order_id     UUID        PRIMARY KEY REFERENCES orders (id) ON DELETE CASCADE,
    current_step VARCHAR(60) NOT NULL,
    payload      JSONB       NOT NULL,
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
