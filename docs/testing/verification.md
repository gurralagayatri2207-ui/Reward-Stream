# Verification and recovery

## Automated checks

From the repository root with JDK 21, Maven 3.9 and a running Docker daemon, use `mvn verify`. Run `mvn -Dtest=ApiTest test` for the PostgreSQL suite alone. Testcontainers starts two separate PostgreSQL 16 instances and Flyway applies V1 and V2 to each. Tests exercise MVC with the real security chain and run the outbox handler explicitly with scheduling disabled. The browser check exercises scheduling separately.

The original Java smoke test runs via `make test-domain`. For the offline pipeline use `cd data-pipeline`, `python -m pip install pytest` and `python -m pytest -q`. These commands do not require the raw dataset.

## Browser check

Use an isolated local stack. This creates customers, purchases and redemptions. Start the app as described in README, then set DEMO_ADMIN_PASSWORD to the bootstrap password from the local configuration and CHROME_BIN to the absolute path of a compatible Chromium executable. Export APP_PORT if it differs from 8080. With Node installed, run from the repository root in Bash.

```bash
npm install --prefix target --ignore-scripts --no-audit --no-fund playwright-core
NODE_PATH="$PWD/target/node_modules" node docs/testing/browser.cjs
```

The check covers registration, admin login, scheduled rewards, customer history, redemption, sign-out and a 375-pixel mobile viewport. This is a separate manual smoke test. CI runs Maven, Python, plain Java, JS syntax and Compose configuration.

## Dead letters

Inspect the transactions database for rows in outbox_events with status DEAD. Match the event id against processed_events in rewards and the aggregate_id against transaction_projections and reward_ledger. No EARN can be correct when the calculation rounded to zero. Check the source transaction, rule window and worker logs before repairing any underlying cause. A source failure following a rewards commit can leave a credit even if the transaction shows FAILED.

For a reconciled purchase only, supply the existing event UUID as a psql variable named event_id in the transactions database. Inspect the returned ID and commit only for the expected row. Roll back otherwise. Preserve both IDs and all consumer receipts.

```sql
BEGIN;
WITH retry AS (
    UPDATE outbox_events e
       SET status='PENDING', attempts=0, available_at=now(), published_at=NULL
      FROM transactions t
     WHERE e.id=:'event_id'::uuid AND e.event_type='PURCHASE'
       AND e.status='DEAD' AND e.aggregate_id=t.id::text AND t.status='FAILED'
    RETURNING e.aggregate_id
)
UPDATE transactions t SET status='PENDING_REWARDS', updated_at=now(), version=version+1
FROM retry WHERE t.id::text=retry.aggregate_id RETURNING t.id;
```

After commit, monitor processing and reconcile again. Never edit or delete ledger entries to force a retry. This manual recovery procedure is not automated by the tests.
