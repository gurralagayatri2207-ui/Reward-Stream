ALTER TABLE redemptions ADD UNIQUE (id, customer_id);
ALTER TABLE transaction_projections ADD UNIQUE (transaction_id, customer_id);
ALTER TABLE reward_ledger
    ADD CHECK ((entry_type = 'REDEEM') = (transaction_id IS NULL)),
    ADD CHECK ((entry_type = 'REDEEM') = (redemption_id IS NOT NULL)),
    ADD FOREIGN KEY (redemption_id, customer_id) REFERENCES redemptions(id, customer_id),
    ADD FOREIGN KEY (transaction_id, customer_id) REFERENCES transaction_projections(transaction_id, customer_id);
CREATE INDEX ix_redemption_history ON redemptions(customer_id, created_at DESC);
CREATE TRIGGER trg_ledger_truncate BEFORE TRUNCATE ON reward_ledger
    FOR EACH STATEMENT EXECUTE FUNCTION reward_ledger_immutable();
