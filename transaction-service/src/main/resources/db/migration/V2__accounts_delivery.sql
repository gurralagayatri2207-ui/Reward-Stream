CREATE TABLE accounts (
    id uuid PRIMARY KEY,
    customer_id varchar(64) UNIQUE REFERENCES customers(id),
    username varchar(64) UNIQUE NOT NULL CHECK (username = lower(username)),
    password_hash text NOT NULL,
    role text NOT NULL CHECK (role IN ('CUSTOMER','ADMIN')),
    created_at timestamptz NOT NULL DEFAULT now(),
    CHECK ((role = 'CUSTOMER') = (customer_id IS NOT NULL))
);
ALTER TABLE transactions ADD CHECK (category IN ('GROCERY','TRAVEL','DINING','FUEL','OTHER'));
ALTER TABLE outbox_events
    DROP CONSTRAINT outbox_events_status_check,
    ADD CHECK (status IN ('PENDING','PUBLISHED','DEAD')),
    ADD CHECK (attempts >= 0),
    ADD COLUMN available_at timestamptz NOT NULL DEFAULT now();
CREATE INDEX ix_due ON outbox_events(available_at, created_at) WHERE status = 'PENDING';
