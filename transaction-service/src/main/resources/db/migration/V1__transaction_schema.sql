-- Transaction service owns this schema. No foreign keys to the rewards schema.
CREATE TABLE customers (
    id            VARCHAR(64)  PRIMARY KEY,           -- stable pseudonymous id (HMAC), never a card number
    display_name  VARCHAR(120) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE merchants (
    id         VARCHAR(64)  PRIMARY KEY,
    name       VARCHAR(200) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE transactions (
    id                      UUID          PRIMARY KEY,
    external_transaction_id VARCHAR(100)  NOT NULL,
    customer_id             VARCHAR(64)   NOT NULL REFERENCES customers (id),
    merchant_id             VARCHAR(64)   NOT NULL REFERENCES merchants (id),
    amount                  NUMERIC(14,2) NOT NULL CHECK (amount > 0),
    currency                CHAR(3)       NOT NULL DEFAULT 'USD' CHECK (currency = 'USD'),
    category                VARCHAR(40)   NOT NULL,
    occurred_at             TIMESTAMPTZ   NOT NULL,
    status                  VARCHAR(30)   NOT NULL
        CHECK (status IN ('ACCEPTED','PENDING_REWARDS','REWARDS_CREDITED','FAILED','REFUNDED')),
    version                 BIGINT        NOT NULL DEFAULT 0,  -- optimistic locking
    created_at              TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_transactions_external_id UNIQUE (external_transaction_id)
);
CREATE INDEX ix_transactions_customer_time ON transactions (customer_id, occurred_at DESC);
CREATE INDEX ix_transactions_status        ON transactions (status);

CREATE TABLE transaction_idempotency (
    idempotency_key     VARCHAR(100) PRIMARY KEY,   -- uniqueness enforced by the database
    payload_fingerprint CHAR(64)     NOT NULL,      -- SHA-256 hex of the canonical request
    transaction_id      UUID         NOT NULL REFERENCES transactions (id),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE outbox_events (
    id             UUID         PRIMARY KEY,
    aggregate_id   VARCHAR(100) NOT NULL,            -- partition key (transaction id)
    event_type     VARCHAR(80)  NOT NULL,
    payload        JSONB        NOT NULL,
    status         VARCHAR(20)  NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','PUBLISHED')),
    attempts       INT          NOT NULL DEFAULT 0,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    published_at   TIMESTAMPTZ
);
CREATE INDEX ix_outbox_pending ON outbox_events (created_at) WHERE status = 'PENDING';
