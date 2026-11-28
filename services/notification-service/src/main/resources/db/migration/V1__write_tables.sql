CREATE TABLE notifications (
    id            UUID         PRIMARY KEY,
    user_id       UUID,
    channel       VARCHAR(20)  NOT NULL CHECK (channel IN ('EMAIL', 'IN_APP')),
    template_code VARCHAR(100) NOT NULL,
    subject       VARCHAR(255) NOT NULL,
    body          TEXT         NOT NULL,
    status        VARCHAR(20)  NOT NULL CHECK (status IN ('SENT', 'FAILED')),
    read_at       TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_notifications_user_channel_created
    ON notifications (user_id, channel, created_at DESC);
