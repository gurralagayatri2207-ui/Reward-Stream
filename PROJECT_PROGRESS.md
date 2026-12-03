# Project progress

## Current milestone
**Milestone 1 (Database and Core Domain): complete.** Acceptance ("database migrations and reward calculation
tests pass") verified on 2026-11-27 with `.\mvnw.cmd clean verify` on Windows 11 + Docker Desktop 29.9.3.

Milestone 0: complete. Milestone 4: preprocessing + fixture done early; replay and 1,000-row import not started.

## Completed and verified
- **Build**: root `pom.xml` (parent `spring-boot-starter-parent` 3.5.16, Java 21) with modules
  `shared-contracts`, `transaction-service`, `rewards-service`. Maven Wrapper 3.3.4 (`mvnw.cmd`, `mvnw`)
  pinned to Maven 3.9.16 with a SHA-256 checksum. Unit tests (`*Test`) run in surefire; Docker-based
  integration tests (`*IT`) run in failsafe during `verify`.
- **shared-contracts**: `EventTypes`, `TransactionCreatedV1` (envelope fields from SPEC section 8, USD-only,
  positive amount with at most 2 decimals). JSON round-trip test.
- **transaction-service**: `TransactionApplication`, `application.yml` (all connection values from env,
  `ddl-auto=validate`), entities `CustomerEntity`, `MerchantEntity`, `TransactionEntity` (`@Version`
  optimistic locking, status changes only via `transitionTo`), `TransactionIdempotencyEntity`; repositories
  with real queries (by external id, paged customer history, count by status); `TransactionStatus` lifecycle.
- **rewards-service**: `RewardsApplication`, `application.yml`; entities `RewardRuleEntity` (effective-dated,
  `endAt` + `toRule`), `LedgerEntryEntity` (`@Immutable`, sign-checked factories `earn`/`refundReversal`/
  `redeem`), `TransactionProjectionEntity`; repositories `RewardRuleRepository.findEffectiveAt`,
  `LedgerRepository.balanceOf/sumByType/...`, `TransactionProjectionRepository`.
  Existing `RewardCalculator`/`CategoryMapper`/`RewardRule` unchanged and now run under Maven.
- **Flyway V1 migrations** for both services applied to real PostgreSQL 16 (Testcontainers), and the full
  Spring context boots against them with Hibernate schema validation.
- Data pipeline: 14/14 pytest pass. `docker compose config` valid.

## Tests run (2026-11-27)
| Command | Result |
|---|---|
| `.\mvnw.cmd clean verify` | **BUILD SUCCESS, 42 tests, 0 failures, 0 skipped** (70 s) |
| - shared-contracts unit | 3 passed |
| - transaction-service unit (`TransactionStatusTest`) | 4 passed |
| - transaction-service IT (`TransactionPersistenceIT`, `TransactionApplicationIT`) on Postgres 16 | 10 passed |
| - rewards-service unit (`RewardCalculatorTest`, `LedgerEntryTest`) | 9 passed |
| - rewards-service IT (`RewardsPersistenceIT`, `RewardsApplicationIT`) on Postgres 16 | 10 passed |
| `python -m pytest` (data-pipeline, Python 3.14.7) | 14 passed |
| `docker compose config` | valid |
| `javac` + `SmokeCheck` (no-Maven fallback) | 12 passed (earlier in this session) |
| `docker compose up` / npm / k6 / Playwright | not run (not in Milestone 1 scope) |

What the integration tests prove against the real database: Flyway V1 is applied; money round-trips exactly
(125.50); paged history is newest-first; optimistic-lock version increments; duplicate external transaction
id, duplicate idempotency key, zero amount, unknown status and unknown customer are rejected by Postgres;
seeded rules equal the SPEC table; rules loaded from Postgres give 125.50 GROCERY = 251, 120.00 = 240,
unknown category = 1 pt/USD; a rate change is effective-dated and old results stay reproducible; balance =
SUM(points) and may go negative; duplicate EARN, wrong-sign EARN, UPDATE and DELETE on the ledger are rejected.

## Environment notes (this machine)
- Java Temurin 21.0.13, Node 26.13.1, Python 3.14.7, Docker 29.9.3 / Compose v5.7.1. Maven, make and psql
  are not installed (Maven not needed: wrapper).
- **Avast Web/Mail Shield intercepts HTTPS**, so Java rejects Maven Central certificates (PKIX error).
  Workaround used: `$env:MAVEN_OPTS = "-Djavax.net.ssl.trustStoreType=Windows-ROOT"` (documented in README).
- **JVM default time zone `Asia/Calcutta` is rejected by postgres:16.** Fixed: tests run with
  `-Duser.timezone=UTC`; both applications set UTC in `main`.
- **Docker Desktop stall**: one run hung ~24 min connecting to the Docker named pipe; it resumed as soon as
  `docker ps` was run (likely Resource Saver). The following clean run took 70 s with no stall.

## Blockers
None for Milestone 2.

## Known issues
- Ledger `rule_id` FK means rules are never deleted, only end-dated (intended).
- `reward_rules.category` has no CHECK constraint; an unknown value would fail when loaded into the
  `RewardCategory` enum. Consider a CHECK in a later migration.
- Entities exist only for tables used so far. `outbox_events`, `redemptions`, `processed_events` have tables
  but no entities yet; they are added in Milestones 5 and 6.
- `SmokeCheck.java` duplicates `RewardCalculatorTest`; kept as the no-Maven fallback (`make test-domain`).
- Mockito prints a "Java agent loaded dynamically" JDK warning during tests (harmless).
- Applications have no web layer yet, so starting them only runs migrations and exits.

## Next milestone
**Milestone 2: Working Transaction API**. `POST /api/v1/transactions` (HTTP 202), `GET /api/v1/transactions/{id}`,
`GET /api/v1/customers/{id}/transactions`; Bean Validation; structured error responses; idempotency
(same key + same payload returns the original, same key + different payload returns 409) enforced by the
`transaction_idempotency` primary key; MockMvc/Testcontainers API integration tests.
