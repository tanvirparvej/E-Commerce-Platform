CREATE TABLE shipments (
    id              UUID         PRIMARY KEY,
    order_id        UUID         NOT NULL UNIQUE,
    user_id         UUID         NOT NULL,
    carrier         VARCHAR(64)  NOT NULL,
    tracking_number VARCHAR(64)  NOT NULL UNIQUE,
    status          VARCHAR(32)  NOT NULL,
    address_json    JSONB        NOT NULL,
    shipped_at      TIMESTAMPTZ,
    delivered_at    TIMESTAMPTZ,
    version         BIGINT       NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_shipments_user_id ON shipments (user_id);
CREATE INDEX idx_shipments_status ON shipments (status);

CREATE TABLE shipment_events (
    id          UUID         PRIMARY KEY,
    shipment_id UUID         NOT NULL REFERENCES shipments (id) ON DELETE CASCADE,
    status      VARCHAR(32)  NOT NULL,
    location    VARCHAR(200),
    description VARCHAR(500),
    occurred_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_shipment_events_shipment_occurred
    ON shipment_events (shipment_id, occurred_at ASC);
