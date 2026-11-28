CREATE TABLE payments (
    id              UUID         PRIMARY KEY,
    order_id        UUID         NOT NULL UNIQUE,
    user_id         UUID         NOT NULL,
    amount_cents    BIGINT       NOT NULL CHECK (amount_cents >= 0),
    currency        VARCHAR(10)  NOT NULL,
    provider        VARCHAR(50)  NOT NULL,
    provider_tx_id  VARCHAR(150),
    status          VARCHAR(30)  NOT NULL,
    idempotency_key VARCHAR(150) NOT NULL UNIQUE,
    failure_reason  VARCHAR(500),
    version         BIGINT       NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_payments_user_id ON payments (user_id, created_at DESC);
CREATE INDEX idx_payments_status ON payments (status);

CREATE TABLE payment_ledger (
    id           UUID         PRIMARY KEY,
    payment_id   UUID         NOT NULL REFERENCES payments (id) ON DELETE CASCADE,
    entry_type   VARCHAR(20)  NOT NULL CHECK (entry_type IN ('DEBIT', 'CREDIT', 'REFUND')),
    account      VARCHAR(64)  NOT NULL,
    amount_cents BIGINT       NOT NULL CHECK (amount_cents > 0),
    currency     VARCHAR(10)  NOT NULL,
    description  VARCHAR(255),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_payment_ledger_payment_id ON payment_ledger (payment_id, created_at ASC);
