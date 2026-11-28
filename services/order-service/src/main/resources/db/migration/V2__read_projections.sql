CREATE TABLE order_summary_view (
    order_id           UUID         PRIMARY KEY,
    order_number       VARCHAR(40)  NOT NULL UNIQUE,
    user_id            UUID         NOT NULL,
    status             VARCHAR(40)  NOT NULL,
    item_count         INT          NOT NULL,
    total_cents        BIGINT       NOT NULL,
    primary_item_name  VARCHAR(255) NOT NULL,
    primary_item_image VARCHAR(1024),
    tracking_number    VARCHAR(100),
    created_at         TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_order_summary_user_created ON order_summary_view (user_id, created_at DESC);
CREATE INDEX idx_order_summary_status_created ON order_summary_view (status, created_at DESC);
