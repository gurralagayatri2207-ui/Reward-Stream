# ADR 1: Immutable ledger, DB-enforced idempotency, transactional outbox
Decision: balances are `SUM(points)` over an append-only ledger; duplicates are blocked by unique indexes; events are written to an outbox row in the same DB transaction as the business change and published afterwards.
Alternatives: mutable balance column (loses audit trail, races), publish to Kafka inside the DB transaction (dual-write can lose or duplicate events), exactly-once Kafka claims (does not cover the DB side).
Trade-offs: eventual consistency between accepted transaction and credited rewards; outbox adds a publisher loop; the publisher may send an event twice after a crash, so consumers must be idempotent (processed_events + ledger unique index).
