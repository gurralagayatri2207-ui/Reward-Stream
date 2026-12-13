# RewardStream audit before implementation

Scope covers the local source snapshot including both V1 migrations, Java rules, Python pipeline, tests, docs and infrastructure. No Git metadata was present to compare remote history.

## P0 — required before handling requests

- No build descriptor, Boot entry point, controllers or account model. Customer and transaction tables exist without write paths. No JWT, credential storage, owner checks, role enforcement, response filtering or safe error boundary. Only trusted issuers should create purchases.
- Existing transaction uniqueness and ledger indexes are useful but no code checks replay payloads or commits a purchase with an event. No serialization protects balance checks from simultaneous debits. Ledger references permit mixed types and orphan redemptions.
- Both databases have V1 SQL but no migration runner. Rules permit overlaps by design (latest start wins). Zero calculated points cannot be inserted as EARN. Explicitly handle this case.

## P1 — reliability and verification

- Outbox has only pending/published states. No worker, backoff, terminal handling or atomic consumer. Keep separate databases and test replay across the commit boundary.
- Tests cover pure reward math, mapping and preprocessing. No API, authentication, ownership, rollback, concurrency or automated PostgreSQL migration coverage. Make test-db prints a pointer only.
- Compose configures infrastructure alone. Kafka and Redis have no clients. No application health, structured logs or CI.

## P2 — user experience and operations

- No frontend files or integrations exist. Provide a small same-origin interface with sign-in, account details, history, balance and redemption.
- Demo CSV is synthetic. Seed rates and category mapping are explicit policy, with no mocked running endpoints. Pipeline emits offline JSONL only, keeps an unbounded deduplication set and accepts short HMAC secrets. Keep imports separate from authenticated writes.
- Document local secrets, recovery and delivery semantics. Existing verification notes describe historical runs only.
