# Reproducing the verification
1. Domain: `make test-domain`.
2. Pipeline: `cd data-pipeline && python -m pytest -q`.
3. Migrations on a throwaway Postgres:
```bash
initdb -D /tmp/pgdata -A trust && pg_ctl -D /tmp/pgdata -o '-p 5433 -k /tmp' -w start
psql -h /tmp -p 5433 -U postgres -c 'create database tx' -c 'create database rw'
psql -h /tmp -p 5433 -U postgres -d tx -v ON_ERROR_STOP=1 -f transaction-service/src/main/resources/db/migration/V1__transaction_schema.sql
psql -h /tmp -p 5433 -U postgres -d rw -v ON_ERROR_STOP=1 -f rewards-service/src/main/resources/db/migration/V1__rewards_schema.sql
```
Expected: both succeed; a second EARN for the same transaction, a negative EARN, and any UPDATE/DELETE on `reward_ledger` all fail.
