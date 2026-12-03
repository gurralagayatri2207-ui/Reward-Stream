# Changelog
## Unreleased
### Milestone 1: database and core domain
- Maven multi-module build (Spring Boot 3.5.16, Java 21) with Maven Wrapper 3.3.4 (Maven 3.9.16).
- `shared-contracts`: versioned `transaction.created.v1` event contract.
- `transaction-service`: JPA entities, repositories, explicit status lifecycle, optimistic locking.
- `rewards-service`: JPA entities/repositories for rules, ledger and projections; effective-dated rules.
- Testcontainers (PostgreSQL 16) integration tests for Flyway migrations and constraints.
- JVMs pinned to UTC (fixes PostgreSQL rejecting the Windows zone id `Asia/Calcutta`).
- README quick start rewritten for Windows PowerShell.

### Milestone 0
- Repo skeleton, Postgres migrations, pure-Java reward math, Python preprocessing pipeline, infra compose.
