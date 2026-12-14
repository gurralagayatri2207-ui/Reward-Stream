# RewardStream

**Transaction-driven rewards platform | Java 21 · Spring Boot · PostgreSQL**

[![CI](https://github.com/gurralagayatri2207-ui/Reward-Stream/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/gurralagayatri2207-ui/Reward-Stream/actions/workflows/ci.yml) ![Java](https://img.shields.io/badge/Java-21-007396) ![Spring Boot](https://img.shields.io/badge/Spring_Boot-6DB33F) ![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1) ![Docker](https://img.shields.io/badge/Docker-2496ED)

RewardStream is a locally runnable fintech engineering project that simulates earning and redeeming loyalty points from USD purchases. It demonstrates reliable transaction processing, duplicate prevention, secure customer access and auditable point balances. No real payments or payouts are processed.

[Features](#features) · [Architecture](#system-architecture) · [Tech stack](#technology-stack) · [Quick start](#quick-start) · [Verification](#testing-and-verification) · [Roadmap](#roadmap)

## Application Demo

Seven synthetic purchases earned 1,844 points. The member can review each credit and choose how many points to redeem.

![Member dashboard and points ledger](docs/screenshots/member-dashboard.png)

<details>
<summary>Purchase history</summary>

Each purchase shows the merchant, amount and reward processing status.

![Purchase history](docs/screenshots/purchase-history.png)

</details>

<details>
<summary>Redemption confirmation</summary>

Redeeming 250 points leaves 1,594 available. The ledger records the debit alongside earlier credits.

![Redemption confirmation](docs/screenshots/redemption.png)

</details>

<details>
<summary>Admin purchase submission</summary>

An administrator enters a customer ID, order reference, merchant, amount and category to record a purchase.

![Admin purchase submission](docs/screenshots/admin-purchase.png)

</details>

## Features

| Capability | Implementation |
| --- | --- |
| Customer experience | Registration, login, purchase history, points balance and redemption history |
| Admin workflow | Submit synthetic purchases for registered customers |
| Reward rules | Effective-dated category rules and deterministic point calculation |
| Reliable delivery | Transactional outbox, polling worker, bounded retries and dead-event state |
| Financial integrity | Append-only signed ledger, idempotency keys and concurrent balance protection |
| Security | BCrypt passwords, signed short-lived JWTs, role and ownership checks |

## System architecture

```mermaid
flowchart LR
    UI[Customer / Admin UI] --> API[Spring Boot REST API]
    API --> TX[(Transaction PostgreSQL)]
    TX --> OUT[Transactional outbox]
    OUT --> W[Polling worker]
    W --> RULE[Reward rules]
    RULE --> RW[(Rewards PostgreSQL)]
    W --> ACK[Source acknowledgement]
    ACK --> TX
    API --> RW
    RW --> L[Append-only ledger]
```

One Spring Boot runtime hosts the API and worker. The transaction and rewards databases have separate responsibilities and Flyway migrations. Delivery is at least once; uniqueness constraints and consumer receipts prevent repeated credits. The worker acknowledges a source event after the rewards transaction commits.

## Engineering highlights

- Atomic purchase, idempotency and outbox creation.
- PostgreSQL advisory locks serialize balance mutations per customer.
- Row locking and bounded retries support recoverable delivery.
- Separate source and rewards database transactions with explicit replay handling.
- Customer-scoped histories and administrator-only purchase submission.

## Technology stack

| Layer | Technologies |
| --- | --- |
| Backend | Java 21, Spring Boot, Spring Security, JDBC, REST |
| Data | PostgreSQL 16, Flyway |
| Frontend | HTML, CSS, JavaScript |
| Delivery | Maven Wrapper, Docker Compose, GitHub Actions |
| Testing | JUnit, Mockito, PostgreSQL integration tests |

Kafka and Redis are optional infrastructure placeholders, not active runtime dependencies.

## Quick start

Prerequisites: JDK 21 and Docker Desktop (Linux containers).

```powershell
.\infrastructure\local.ps1
```

The Windows launcher generates local secrets on first use, verifies the Maven build and starts Compose. Open [the application](http://localhost:8080) or [health endpoint](http://localhost:8080/actuator/health). For Linux/macOS and secret setup, expand the reference below.

Demo: register a customer, sign in separately as the configured admin, submit a unique $10.25 grocery purchase, then refresh the customer balance. It earns 20 points; redeeming five leaves 15.

## Repository structure

```text
Reward-Stream/
├── rewards-service/      # Java runtime, API, UI, reward rules and tests
├── transaction-service/  # Transaction database migrations
├── data-pipeline/        # Offline synthetic dataset preprocessing
├── infrastructure/       # Local launch and database setup
├── docs/                 # Architecture decisions, audits and verification
├── .github/workflows/    # Continuous integration
├── compose.yaml
└── pom.xml
```

## Testing and verification

Run `./mvnw.cmd verify` on Windows or `sh ./mvnw verify` on Linux/macOS with Docker available. Tests cover rewards math, authorization, database constraints, replay and concurrent spending. See the [verification guide](docs/testing/verification.md), [engineering audit](docs/final-audit.md) and [CI history](https://github.com/gurralagayatri2207-ui/Reward-Stream/actions).

## Roadmap

| Status | Scope |
| --- | --- |
| Implemented | Local rewards workflow, API, UI, database migrations, outbox and automated tests |
| Planned | Automated reconciliation, operational alerts, secret rotation, load testing and deployment |
| Optional | Kafka delivery, Redis caching and dataset-to-API ingestion |
| Out of scope today | Real payments, refunds and external redemption fulfillment |

## Documentation

[Architecture decision](docs/adr/0001-immutable-ledger-and-outbox.md) · [Dataset pipeline](docs/dataset/README.md) · [Project progress](PROJECT_PROGRESS.md) · [Verification](docs/testing/verification.md) · [License](LICENSE)

## Detailed setup and API reference

<details>
<summary>Expand the original operational guide, API contracts, migration notes and limitations</summary>

A simulated USD rewards system with Java 21, Spring Boot, PostgreSQL 16 and a same-origin browser UI. It handles synthetic purchases and point debits. It does not process payments or fulfill real-world redemptions.

## Run locally

Start Docker Desktop with Linux containers. Use JDK 21 and the included Maven Wrapper. Run commands from the folder containing pom.xml. On Windows PowerShell the launcher generates independent random secrets in .env on first use, runs Maven verification with Windows certificate trust and starts Compose. The first run needs network access for dependencies.

```powershell
.\infrastructure\local.ps1
```

On Linux or macOS with OpenSSL, generate .env once, then build and start.

```bash
if [ ! -e .env ]; then
  (umask 077
   while IFS= read -r line; do
     case "$line" in
       *=CHANGE_ME*) printf '%s=%s\n' "${line%%=*}" "$(openssl rand -hex 32)" ;;
       *) printf '%s\n' "$line" ;;
     esac
   done < .env.example > .env)
fi
sh ./mvnw verify && docker compose --profile app up -d --wait
```

Visit [RewardStream](http://localhost:8080) and [health](http://localhost:8080/actuator/health). Change APP_PORT or PG_PORT in .env for host port conflicts. Existing .env files need every placeholder replaced. Keep .env private. Stop with `docker compose --profile app down`. This preserves PostgreSQL data. Compose mounts the packaged jar. After code changes, rebuild and recreate the app container.

1. Create a customer account using a lowercase username and a password of at least 12 characters (maximum 72 UTF-8 bytes). Copy the displayed customer ID.
2. In a separate tab sign in as `admin` with DEMO_ADMIN_PASSWORD from .env. Enter the ID, a unique external reference, merchant, USD amount and category.
3. Refresh the customer view after the worker runs. A $10.25 grocery purchase earns 20 points. Redeem 5 and check the ledger and redemption history.

An empty DEMO_ADMIN_PASSWORD disables bootstrap. Changing it does not rotate an existing admin password. The PostgreSQL image also uses its initialization credentials only on first boot. Use fresh databases for a new installation. For existing manually created V1 schemas, back up, verify actual DDL and data against V1 and arrange an explicit Flyway baseline at 1 before upgrading. The application will not silently baseline an unknown schema.

## Architecture

The root Maven build compiles the existing rewards-service Java tree and packages both migration directories separately. One Boot process runs HTTP and polling. The transaction database owns customers, accounts, purchases, replay fingerprints and the source outbox. The rewards database owns rules, consumer receipts, projections, redemptions and an append-only ledger. Flyway migrates each independently at startup. The two databases share local development credentials. Redis and Kafka are unused and remain available under the optional extras profile.

- Registration commits a customer and a BCrypt account atomically. The API accepts a 15-minute signed bearer token. UI sessions stay in memory and end on reload. Sign-out discards the token locally.
- An admin purchase commits the transaction, idempotency record and outbox entry together. The transaction ID references immutable purchase inputs. Only status and processing metadata change.
- The worker locks one due row with SKIP LOCKED, loads the purchase and commits the rewards transaction before acknowledging the outbox row. It polls every second for up to 50 events. Processing is at least once with bounded retries. Receipt and projection uniqueness plus ledger indexes prevent duplicate credits on replay. No distributed atomic commit or guaranteed processing order. Balances can update before acknowledgment.
- Existing effective-dated rules select the latest applicable start at purchase time with OTHER fallback. Points are floor(amount × rate). Seed rates are 2 for grocery and fuel, 3 for dining and travel and 1 otherwise. REWARDS_CREDITED includes successful zero-point processing, which creates no ledger entry.
- Every balance-changing path takes the same transaction-scoped advisory lock per customer in rewards. Under READ COMMITTED, a separate balance query after lock acquisition sees committed debits. A redemption and its negative entry commit together. Balance is the sum of signed ledger points.
- Recorded failures retry after 1, 2, 4 and 8 seconds. The fifth marks the event DEAD and a pending purchase FAILED. A source database outage can roll back the attempt counter. Monitor backlog age and DEAD rows separately from health. Reconcile processed_events, transaction_projections and reward_ledger before manually requeuing a failed event. See [verification and recovery](docs/testing/verification.md).

## HTTP API

JSON under `/api`. Send `Authorization: Bearer <token>` after login. All customer endpoints derive ownership from the signed token. Errors use an `error` string. Typical statuses are 400 for invalid input, 401 for invalid authentication, 403 for denied role, 404 for inaccessible purchases and 409 for conflicting keys, duplicate identifiers or insufficient points.

| Method and path | Access | Input or result |
|---|---|---|
| POST /register | Public | username, password, displayName → token |
| POST /login | Public | username, password → token |
| GET /account | Signed in | Account ID, username, role, customer_id and created_at |
| GET, PUT /customers/me | Customer | Read profile or replace displayName |
| GET /admin/customers | Admin | Paged IDs and display names |
| POST /admin/transactions | Admin | Purchase → id |
| GET /transactions | Customer | Paged purchases, optional status |
| GET /transactions/{id} | Customer | Purchase details |
| GET /rewards | Customer | Available points |
| GET /rewards/ledger | Customer | Paged entries, optional type such as EARN or REDEEM |
| POST /redemptions | Customer | Positive integer points → id |
| GET /redemptions | Customer | Paged redemptions |

Lists return arrays with zero-based page, size 1–100 (default 20) and sort asc or desc by creation time and ID (default desc). Both financial POST routes require `Idempotency-Key` of 1–100 letters, digits, dots, underscores, colons or hyphens. Use a fresh UUID for each intent and reuse it on uncertain outcomes. Purchase keys and external references are global. Redemption keys are customer-specific. Matching retries return the same ID. Changed input conflicts.

```json
{
  "customerId": "<registered customer UUID>",
  "externalTransactionId": "order-001",
  "merchant": "Market",
  "amount": "10.25",
  "category": "GROCERY"
}
```

Use GROCERY, FUEL, DINING, TRAVEL or OTHER. Amount is positive with at most two decimal places. Currency is fixed to USD and time is assigned by the server. A redemption body looks like `{"points":5}`. Never submit payment credentials or personal data in free-text fields.

## Verification and scope

Run `.\mvnw.cmd verify` in Windows PowerShell or `sh ./mvnw verify` in Bash with Docker available for JUnit, Mockito and two throwaway PostgreSQL databases. See [Windows and Bash verification](docs/testing/verification.md), [initial audit](docs/gap-report.md) and [progress](PROJECT_PROGRESS.md).

The [offline dataset pipeline](docs/dataset/README.md) uses a separate random PSEUDONYM_HMAC_SECRET of at least 32 characters exported in the shell. Its JSONL output is not imported by the HTTP API. Raw datasets stay untracked. Rotating the secret changes pseudonyms.

Before real use, add HTTPS termination, dedicated least-privilege migration and runtime identities, secret rotation, login throttling, token revocation, monitoring, backup and restore drills, and reconciliation operations. Refunds, customer lifecycle administration and external payout fulfillment are outside this implementation. Console logs use ECS JSON. Health exposes status only.

</details>
