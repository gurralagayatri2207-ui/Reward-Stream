# Agent guide
- Never claim a test passed unless it was run. Record blocked checks in PROJECT_PROGRESS.md.
- Money is BigDecimal / NUMERIC only. The reward ledger is append-only.
- Do not commit .env, secrets, or the raw Kaggle CSVs. Never log `cc_num`.
- Each service owns its schema; no cross-service foreign keys.
- Verify with: `make test-domain`, `make test-pipeline`, migrations on a throwaway Postgres.
