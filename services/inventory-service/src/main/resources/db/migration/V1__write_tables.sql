CREATE TABLE inventory_items (
    id             UUID         PRIMARY KEY,
    sku            VARCHAR(120) NOT NULL UNIQUE,
    warehouse_code VARCHAR(64)  NOT NULL DEFAULT 'DEFAULT',
    available_qty  INT          NOT NULL CHECK (available_qty >= 0),
    reserved_qty   INT          NOT NULL CHECK (reserved_qty >= 0),
    version        BIGINT       NOT NULL DEFAULT 0,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE stock_reservations (
    id         UUID         PRIMARY KEY,
    order_id   UUID         NOT NULL,
    sku        VARCHAR(120) NOT NULL,
    quantity   INT          NOT NULL CHECK (quantity > 0),
    status     VARCHAR(20)  NOT NULL,
    expires_at TIMESTAMPTZ  NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_stock_reservations_order_sku UNIQUE (order_id, sku)
);

CREATE INDEX idx_stock_reservations_status_expires
    ON stock_reservations (status, expires_at)
    WHERE status = 'RESERVED';

CREATE TABLE stock_ledger (
    id           UUID         PRIMARY KEY,
    sku          VARCHAR(120) NOT NULL,
    delta        INT          NOT NULL,
    reason       VARCHAR(100) NOT NULL,
    reference_id VARCHAR(120),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_stock_ledger_sku_created ON stock_ledger (sku, created_at DESC);
