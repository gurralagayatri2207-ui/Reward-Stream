-- Rewards service owns this schema. Customer/transaction ids are plain values, not cross-service FKs.
CREATE TABLE reward_rules (
    id             BIGSERIAL    PRIMARY KEY,
    category       VARCHAR(40)  NOT NULL,
    points_per_usd NUMERIC(6,2) NOT NULL CHECK (points_per_usd >= 0),
    effective_from TIMESTAMPTZ  NOT NULL,
    effective_to   TIMESTAMPTZ,                       -- NULL = open ended
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_rule_window CHECK (effective_to IS NULL OR effective_to > effective_from),
    CONSTRAINT uq_rule_start UNIQUE (category, effective_from)
);

CREATE TABLE transaction_projections (
    transaction_id VARCHAR(64)   PRIMARY KEY,
    customer_id    VARCHAR(64)   NOT NULL,
    amount         NUMERIC(14,2) NOT NULL CHECK (amount > 0),
    category       VARCHAR(40)   NOT NULL,
    occurred_at    TIMESTAMPTZ   NOT NULL,
    status         VARCHAR(30)   NOT NULL,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX ix_projection_customer ON transaction_projections (customer_id, occurred_at DESC);

-- Immutable ledger: rows are only ever inserted. Balance = SUM(points).
CREATE TABLE reward_ledger (
    id             BIGSERIAL    PRIMARY KEY,
    customer_id    VARCHAR(64)  NOT NULL,
    entry_type     VARCHAR(20)  NOT NULL CHECK (entry_type IN ('EARN','REFUND_REVERSAL','REDEEM')),
    points         BIGINT       NOT NULL,             -- EARN > 0, REFUND_REVERSAL < 0, REDEEM < 0
    transaction_id VARCHAR(64),                       -- reference for EARN / REFUND_REVERSAL
    redemption_id  UUID,                              -- reference for REDEEM
    rule_id        BIGINT       REFERENCES reward_rules (id),
    correlation_id VARCHAR(100),
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_ledger_sign CHECK (
        (entry_type = 'EARN' AND points > 0) OR
        (entry_type IN ('REFUND_REVERSAL','REDEEM') AND points < 0)),
    CONSTRAINT ck_ledger_ref CHECK (
        (entry_type IN ('EARN','REFUND_REVERSAL') AND transaction_id IS NOT NULL) OR
        (entry_type = 'REDEEM' AND redemption_id IS NOT NULL))
);
-- At most one EARN and one REVERSAL per transaction: duplicate delivery cannot double credit.
CREATE UNIQUE INDEX uq_ledger_txn_type ON reward_ledger (transaction_id, entry_type)
    WHERE entry_type IN ('EARN','REFUND_REVERSAL');
CREATE UNIQUE INDEX uq_ledger_redemption ON reward_ledger (redemption_id) WHERE entry_type = 'REDEEM';
CREATE INDEX ix_ledger_customer ON reward_ledger (customer_id, created_at DESC);

-- Block UPDATE and DELETE on the ledger at the database level.
CREATE FUNCTION reward_ledger_immutable() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'reward_ledger is append-only';
END;
$$ LANGUAGE plpgsql;
CREATE TRIGGER trg_reward_ledger_immutable
    BEFORE UPDATE OR DELETE ON reward_ledger
    FOR EACH ROW EXECUTE FUNCTION reward_ledger_immutable();

CREATE TABLE redemptions (
    id              UUID         PRIMARY KEY,
    customer_id     VARCHAR(64)  NOT NULL,
    points          BIGINT       NOT NULL CHECK (points > 0),
    idempotency_key VARCHAR(100) NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_redemption_key UNIQUE (customer_id, idempotency_key)
);

CREATE TABLE processed_events (
    event_id     UUID         PRIMARY KEY,            -- consumer idempotency marker
    event_type   VARCHAR(80)  NOT NULL,
    processed_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE outbox_events (
    id           UUID         PRIMARY KEY,
    aggregate_id VARCHAR(100) NOT NULL,
    event_type   VARCHAR(80)  NOT NULL,
    payload      JSONB        NOT NULL,
    status       VARCHAR(20)  NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','PUBLISHED')),
    attempts     INT          NOT NULL DEFAULT 0,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    published_at TIMESTAMPTZ
);
CREATE INDEX ix_rewards_outbox_pending ON outbox_events (created_at) WHERE status = 'PENDING';

-- Initial effective-dated rules from the spec (epoch start so history stays reproducible).
INSERT INTO reward_rules (category, points_per_usd, effective_from) VALUES
 ('GROCERY', 2, '2000-01-01T00:00:00Z'),
 ('DINING',  3, '2000-01-01T00:00:00Z'),
 ('TRAVEL',  3, '2000-01-01T00:00:00Z'),
 ('FUEL',    2, '2000-01-01T00:00:00Z'),
 ('OTHER',   1, '2000-01-01T00:00:00Z');
