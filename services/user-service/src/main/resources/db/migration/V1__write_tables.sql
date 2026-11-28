CREATE TABLE user_profiles (
    user_id    UUID         PRIMARY KEY,
    email      VARCHAR(255) NOT NULL UNIQUE,
    first_name VARCHAR(100),
    last_name  VARCHAR(100),
    phone      VARCHAR(30),
    avatar_url VARCHAR(500),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE addresses (
    id             UUID         PRIMARY KEY,
    user_id        UUID         NOT NULL REFERENCES user_profiles(user_id) ON DELETE CASCADE,
    label          VARCHAR(60)  NOT NULL,
    recipient_name VARCHAR(150) NOT NULL,
    line1          VARCHAR(255) NOT NULL,
    line2          VARCHAR(255),
    city           VARCHAR(100) NOT NULL,
    state          VARCHAR(100),
    postal_code    VARCHAR(30)  NOT NULL,
    country        VARCHAR(100) NOT NULL,
    is_default     BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_addresses_user_id ON addresses (user_id);
CREATE UNIQUE INDEX ux_addresses_user_default ON addresses (user_id) WHERE is_default = TRUE;
