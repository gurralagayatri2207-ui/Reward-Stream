# RewardStream

Event-driven credit-card transactions and rewards processing platform (simulated; not a real payment processor).

Status: **Milestone 1 (database and core domain) complete. No REST API or running application yet.**
See [PROJECT_PROGRESS.md](PROJECT_PROGRESS.md) for exactly what works and what is not yet verified.

## What exists and is verified
| Piece | Location | How it was verified |
|---|---|---|
| Maven multi-module build (Spring Boot 3.5, Java 21) + Maven Wrapper | `pom.xml`, `*/pom.xml`, `mvnw.cmd`, `mvnw` | `.\mvnw.cmd clean verify` |
| Versioned event contract `transaction.created.v1` | `shared-contracts` | JUnit: validation + JSON round trip |
| Transaction schema (Flyway), JPA entities, repositories, status lifecycle | `transaction-service` | JUnit + Testcontainers on real PostgreSQL 16 |
| Rewards schema, append-only ledger, effective-dated rules, entities, repositories | `rewards-service` | JUnit + Testcontainers on real PostgreSQL 16 (duplicate EARN, wrong sign, UPDATE and DELETE are rejected by the database) |
| Reward math + Sparkov category mapping (pure Java) | `rewards-service/.../rules` | `RewardCalculatorTest` (JUnit) and against rules loaded from Postgres |
| Data pipeline (CSV -> clean JSONL, HMAC pseudonyms, import report) | `data-pipeline` | `python -m pytest` |
| Infra compose (Postgres, Redis, Kafka KRaft) | `compose.yaml` | `docker compose config` only; containers not started yet |

## Not built yet
REST APIs, outbox publisher, Kafka consumers, redemption/refund flows, Redis cache, auth, React frontend,
CI workflows, k6 benchmarks, screenshots. Nothing in this list is claimed to work.

## Prerequisites
- Java 21 (JDK). Maven is **not** needed: the wrapper downloads Maven 3.9.16 on first use.
- Docker Desktop running (the integration tests start PostgreSQL 16 with Testcontainers).
- Python 3.11+ for the data pipeline.

## Quick start (Windows PowerShell)
Run from the repository root.

```powershell
# 1. Local settings (replace every CHANGE_ME in .env)
Copy-Item .env.example .env

# 2. Backend build + all tests (unit tests, then Testcontainers integration tests)
.\mvnw.cmd clean verify

# 3. Data pipeline tests
cd data-pipeline
python -m venv .venv
.\.venv\Scripts\Activate.ps1          # if blocked: Set-ExecutionPolicy -Scope CurrentUser RemoteSigned
pip install -e ".[dev]"
python -m pytest -q

# 4. Preprocess the committed 30-row demo fixture
$env:PSEUDONYM_HMAC_SECRET = "pick-a-long-random-local-secret"
python -m rewardstream_data.preprocess --input fixtures/demo_transactions.csv --out-dir out
cd ..

# 5. Infrastructure only (Postgres, Redis, Kafka)
docker compose up -d
```

macOS/Linux: the same steps with `cp .env.example .env`, `./mvnw clean verify` and `. .venv/bin/activate`.

### Troubleshooting (Windows)
- **`PKIX path building failed` while Maven downloads dependencies.** An antivirus with HTTPS scanning
  (for example Avast/AVG Web Shield) re-signs HTTPS traffic with its own root certificate, which Windows
  trusts but Java does not. Tell Maven's JVM to use the Windows certificate store, then re-run:
  ```powershell
  $env:MAVEN_OPTS = "-Djavax.net.ssl.trustStoreType=Windows-ROOT"
  .\mvnw.cmd clean verify
  ```
- **Integration tests hang at "Loaded NpipeSocketClientProviderStrategy".** Docker Desktop's Resource Saver
  mode may have put the engine to sleep. Run `docker ps` once (or turn off Resource Saver in Docker Desktop
  settings) and the tests continue.
- **`invalid value for parameter "TimeZone": "Asia/Calcutta"`.** Already handled: tests and services run in
  UTC. If you start a service another way, pass `-Duser.timezone=UTC`.

## Design decisions in the code so far
- Money is `NUMERIC(14,2)` in Postgres and `BigDecimal` in Java; points = `floor(amount x rate)`.
- Reward rules are effective-dated (a rate change end-dates the old row and inserts a new one), so past
  calculations stay reproducible.
- The ledger is append-only: Hibernate `@Immutable` plus a database trigger that rejects UPDATE/DELETE,
  and a unique index per (transaction, entry type) so duplicate event delivery cannot double-credit.
- Flyway owns the schema; Hibernate runs with `ddl-auto=validate` and fails startup if an entity drifts.
- Services own separate databases; no cross-service foreign keys.
- Transaction status changes go through an explicit lifecycle with optimistic locking (`version` column).
- All JVMs run in UTC.
- `is_fraud` is dropped during preprocessing. Card numbers are never stored or logged; customer ids are
  HMAC pseudonyms from an env-provided secret.

## Dataset
Sparkov synthetic transactions (Kaggle `kartik2112/fraud-detection`). Do not commit the raw files.
See [docs/dataset/README.md](docs/dataset/README.md). A 30-row synthetic fixture is committed for offline demos.

## Known limitations
See [PROJECT_PROGRESS.md](PROJECT_PROGRESS.md).
