# REWARDSTREAM — PRODUCTION-GRADE FULL-STACK ENGINEERING IMPLEMENTATION

## ROLE AND RESPONSIBILITIES

You are the principal software engineer, backend architect, full-stack developer, database engineer, DevOps engineer, and QA lead responsible for implementing RewardStream.

You are working inside my local project repository using an autonomous coding agent such as OpenAI Codex.

Your task is to design, implement, integrate, execute, test, debug, and document a real, functional application.

**Do not produce an architecture proposal without implementation. Do not create empty classes, placeholder functions, disconnected UI screens, or a repository consisting only of configuration files.**

Deliver a functioning software system.

Work incrementally, completing and validating each milestone before proceeding to the next.

Never claim implementation, testing, or deployment succeeded unless you have verified it.

---

# 1. PRODUCT DEFINITION

## Project Name
RewardStream

## Product Type
Event-Driven Credit Card Transactions and Rewards Processing Platform

## Product Vision

Build a realistic, simulated financial rewards processing platform inspired by credit-card loyalty systems.

The application processes historical synthetic financial transactions as if they were incoming purchases.

It should:

1. Ingest transactions.
2. Validate transaction data.
3. Detect duplicate submissions.
4. Persist transactions reliably.
5. Publish transaction events through Apache Kafka.
6. Calculate rewards using configurable business rules.
7. Maintain an immutable reward-points ledger.
8. Support refunds and reward redemptions.
9. Cache customer reward balances using Redis.
10. Display accurate data in customer and administrator dashboards.
11. Recover from component failures without issuing duplicate rewards.
12. Provide reproducible automated tests and performance measurements.

This is a technical portfolio project for early-career software engineering roles at companies such as Amazon, American Express, Walmart, Oracle, and fintech companies.

Focus on demonstrating software engineering fundamentals, backend correctness, data consistency, distributed-system behavior, and maintainable production-style code.

This is a simulated rewards platform, not a real financial processor. Do not integrate live payment rails or claim banking certification.

---

# 2. APPROVED TECHNOLOGY STACK

## Backend

- Java 21 LTS
- Spring Boot
- Spring Web
- Spring Data JPA
- Spring Validation
- Spring Security
- Spring Kafka
- Spring Actuator
- Maven
- Flyway
- Jackson
- OpenAPI / Swagger

Use compatible, currently supported stable library versions. Verify compatibility before pinning dependencies.

## Data Storage

- PostgreSQL
- Redis
- Apache Kafka using KRaft mode

## Frontend

- React
- TypeScript
- Vite
- Tailwind CSS
- TanStack Query
- React Router
- Recharts
- Lucide icons

Use accessible, responsive components and a consistent design system.

## Dataset Processing

- Python 3.11+
- Pandas where appropriate
- CSV streaming for large datasets
- Requests or HTTPX
- Pytest

## Testing

- JUnit 5
- Mockito
- Spring Boot Test
- Testcontainers
- Pytest
- Frontend component tests
- Playwright for end-to-end tests
- k6 for performance testing

## DevOps

- Docker
- Docker Compose
- Git
- GitHub
- GitHub Actions
- Environment-based configuration

Prefer straightforward, reliable solutions over unnecessary libraries.

---

# 3. REAL DATASET REQUIREMENTS

## Selected Dataset

Sparkov Synthetic Credit Card Transactions

Source:
https://www.kaggle.com/datasets/kartik2112/fraud-detection

Expected files:

- fraudTrain.csv
- fraudTest.csv

The dataset contains approximately 1.85 million simulated transactions across both files.

## Important Columns

- trans_date_trans_time
- cc_num
- merchant
- category
- amt
- trans_num
- is_fraud

Inspect the actual downloaded schema rather than assuming every column will always exist.

## Data Processing Requirements

Implement an executable Python preprocessing pipeline.

The pipeline must:

1. Validate the input file and column names.
2. Read transactions in bounded batches.
3. Reject or quarantine invalid records.
4. Parse timestamps safely.
5. Validate transaction amounts.
6. Normalize merchant identifiers.
7. Convert dataset categories to supported rewards categories.
8. Generate stable internal customer IDs.
9. Preserve unique external transaction IDs.
10. Preserve source currency as USD.
11. Generate clean records for API ingestion.
12. Produce an import report with accepted, skipped, and invalid record counts.

Do not store or log original `cc_num` values.

Use deterministic HMAC-based pseudonymization with an environment-provided secret. Never hardcode that secret.

Do not accidentally expose personal details from the CSV in logs, database records, API responses, or screenshots.

The `is_fraud` column must not influence normal transaction processing. It may be retained in a separate offline evaluation dataset for future ML work.

## Dataset Availability

The application must run even when Kaggle credentials or external network access are unavailable.

Provide a small, deterministic synthetic demo fixture that can be used without downloading the dataset.

Do not commit the original large Kaggle files.

Document dataset download, attribution, licensing considerations, and preprocessing.

---

# 4. SYSTEM ARCHITECTURE

Implement a clean, modular architecture with these major components.

### Transaction Service

Responsibilities:

- Accept incoming transactions.
- Validate transaction requests.
- Enforce idempotency.
- Manage transaction records.
- Expose transaction history.
- Produce transactional outbox events.
- Handle transaction lifecycle transitions.

### Rewards Service

Responsibilities:

- Consume Kafka transaction events.
- Apply reward rules.
- Record earned points.
- Process reversals and redemptions.
- Maintain the reward ledger.
- Expose customer rewards APIs.
- Provide rewards-processing status.

### Data Pipeline

Responsibilities:

- Read the source CSV.
- Clean and normalize records.
- Generate pseudonymous identifiers.
- Seed demo customers and merchants.
- Replay transactions at configurable rates.
- Report import progress and failures.

### Customer Frontend

Responsibilities:

- Display customer reward balances.
- Show transaction history.
- Show rewards by category.
- Explain points earned per purchase.
- Display processing status.
- Support demo redemption workflows.

### Administrator Frontend

Responsibilities:

- Monitor transaction processing.
- Inspect failed or duplicate requests.
- View issued rewards.
- Inspect data-import progress.
- Display service health.
- Show reliable processing metrics.
- Manage demo reward rules.

### Infrastructure

Responsibilities:

- PostgreSQL persistence.
- Kafka event messaging.
- Redis caching.
- Docker-based local orchestration.
- Automated builds and tests.

## Architectural Requirements

Use clear service ownership and boundaries.

Each independently deployed backend service must own its database schema. Avoid direct cross-service table manipulation.

Define shared event contracts explicitly.

Do not introduce circular service dependencies.

Prefer a REST API-based integration boundary for queries and Kafka for asynchronous events.

Document the consistency model and explain why reward processing is eventually consistent.

Use a transactional outbox instead of publishing Kafka events directly inside business database transactions.

Kafka consumers must be idempotent.

Do not claim exactly-once end-to-end delivery. Guarantee that duplicate deliveries do not create duplicate business effects.

---

# 5. REQUIRED REPOSITORY STRUCTURE

Create the following professional monorepo structure.

Adjust minor package details only when necessary for correct builds.

```text
rewardstream/
│
├── README.md
├── LICENSE
├── .gitignore
├── .editorconfig
├── .env.example
├── Makefile
├── pom.xml
├── compose.yaml
├── PROJECT_PROGRESS.md
├── CHANGELOG.md
│
├── AGENTS.md
│
├── transaction-service/
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/
│       ├── main/
│       │   ├── java/com/rewardstream/transaction/
│       │   │   ├── TransactionApplication.java
│       │   │   ├── config/
│       │   │   ├── controller/
│       │   │   ├── dto/
│       │   │   ├── domain/
│       │   │   ├── entity/
│       │   │   ├── repository/
│       │   │   ├── service/
│       │   │   ├── security/
│       │   │   ├── exception/
│       │   │   ├── event/
│       │   │   └── outbox/
│       │   └── resources/
│       │       ├── application.yml
│       │       └── db/migration/
│       └── test/java/
│
├── rewards-service/
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/
│       ├── main/
│       │   ├── java/com/rewardstream/rewards/
│       │   │   ├── RewardsApplication.java
│       │   │   ├── config/
│       │   │   ├── controller/
│       │   │   ├── dto/
│       │   │   ├── domain/
│       │   │   ├── entity/
│       │   │   ├── repository/
│       │   │   ├── service/
│       │   │   ├── rules/
│       │   │   ├── ledger/
│       │   │   ├── consumer/
│       │   │   ├── cache/
│       │   │   ├── security/
│       │   │   └── exception/
│       │   └── resources/
│       │       ├── application.yml
│       │       └── db/migration/
│       └── test/java/
│
├── shared-contracts/
│   ├── pom.xml
│   └── src/
│       ├── main/java/
│       └── test/java/
│
├── frontend/
│   ├── package.json
│   ├── index.html
│   ├── vite.config.ts
│   ├── tsconfig.json
│   ├── Dockerfile
│   └── src/
│       ├── main.tsx
│       ├── App.tsx
│       ├── components/
│       │   ├── layout/
│       │   ├── ui/
│       │   ├── dashboard/
│       │   ├── charts/
│       │   └── tables/
│       ├── pages/
│       │   ├── customer/
│       │   └── admin/
│       ├── hooks/
│       ├── services/
│       ├── types/
│       ├── routes/
│       ├── styles/
│       └── tests/
│
├── data-pipeline/
│   ├── pyproject.toml
│   ├── src/rewardstream_data/
│   │   ├── preprocess.py
│   │   ├── validate.py
│   │   ├── mappings.py
│   │   ├── pseudonymize.py
│   │   ├── seed.py
│   │   ├── replay.py
│   │   └── reports.py
│   ├── tests/
│   └── fixtures/
│
├── infrastructure/
│   ├── docker/
│   ├── kafka/
│   ├── postgres/
│   └── monitoring/
│
├── tests/
│   ├── integration/
│   ├── e2e/
│   ├── performance/
│   └── fixtures/
│
├── docs/
│   ├── architecture/
│   ├── adr/
│   ├── api/
│   ├── database/
│   ├── dataset/
│   ├── operations/
│   ├── testing/
│   └── screenshots/
│
└── .github/
    ├── workflows/
    │   ├── backend-ci.yml
    │   ├── frontend-ci.yml
    │   └── data-pipeline-ci.yml
    └── pull_request_template.md
```

Do not create empty directories merely to satisfy this structure.

Every generated module must have a real responsibility.

If a component is scheduled for a later milestone, create its directory when its implementation begins.

---

# 6. REWARDS BUSINESS LOGIC

Implement configurable reward rules.

Initial rules:

| Category | Points per USD |
|----------|----------------|
| Grocery | 2 |
| Dining | 3 |
| Travel | 3 |
| Fuel | 2 |
| Other | 1 |

The Sparkov dataset uses more detailed categories such as `grocery_pos`, `grocery_net`, `food_dining`, and `gas_transport`.

Define an explicit mapping table for the actual source categories.

Unknown categories use the default rate of 1 point per USD, with a documented warning or mapping report.

## Reward Calculation

Use Java `BigDecimal` for monetary values.

Do not use floating-point arithmetic for money.

Points awarded:

floor(transaction amount in USD × applicable points-per-dollar rate).

Example:

Transaction amount: $125.50

Category: Grocery

Rate: 2 points per USD

Points: 251

Use effective-dated reward rules so historical calculations remain reproducible after administrators change a rate.

## Reward Ledger

Use an immutable ledger.

Entries include:

- EARN
- REFUND_REVERSAL
- REDEEM

Never delete historical reward records to change balances.

Implement transaction references, timestamps, unique constraints, and audit metadata.

Support full refunds first. Partial refunds are out of scope until full-refund correctness is verified.

If already-redeemed rewards are later reversed, preserve the reversal in the ledger, expose any negative net balance as points owed, and prevent further redemptions until the balance is sufficient.

---

# 7. TRANSACTION PROCESSING AND IDEMPOTENCY

Implement:

- Unique external transaction IDs.
- Idempotency keys for requests.
- Payload fingerprint checking.
- PostgreSQL uniqueness constraints.
- Safe concurrent request handling.
- Explicit transaction state transitions.
- Structured error responses.

A repeated identical request must return the original transaction result.

A repeated idempotency key with different request content must return HTTP 409 Conflict.

Do not use unsafe check-then-insert logic without database-enforced uniqueness.

### Transaction States

Define a documented lifecycle supporting:

- ACCEPTED
- PENDING_REWARDS
- REWARDS_CREDITED
- FAILED
- REFUNDED

Keep cross-service status updates consistent with the chosen event-driven architecture.

Do not assume that accepting a transaction means rewards have already been credited.

---

# 8. KAFKA EVENT PROCESSING

Create versioned event contracts.

At minimum:

- transaction.created.v1
- transaction.refunded.v1
- rewards.credited.v1
- rewards.reversed.v1

Each event must include:

- eventId
- eventType
- schemaVersion
- transactionId
- customerId
- occurredAt
- correlationId
- required event-specific data

Use transaction IDs as partition keys where transaction ordering is required.

## Transactional Outbox

Implement reliable publication:

1. Begin database transaction.
2. Save the business record.
3. Save the corresponding outbox record.
4. Commit.
5. Publish the pending event to Kafka.
6. Confirm broker acknowledgement.
7. Mark the outbox record published.

Account for crashes between Kafka acknowledgement and the database update.

## Consumer Reliability

Implement:

- Idempotent message processing.
- Database uniqueness constraints.
- Retryable and non-retryable error classification.
- Bounded retries.
- Backoff.
- Dead-letter handling.
- Structured error logs.
- Consumer restart recovery.

The ledger write and processed-event marker must commit atomically.

Kafka offset acknowledgement must occur only after the relevant database transaction succeeds.

Add integration tests for duplicate delivery and consumer recovery.

---

# 9. POSTGRESQL DATABASE DESIGN

Use Flyway migrations.

Required logical tables:

### Transaction Service

- customers
- merchants
- transactions
- transaction_idempotency
- outbox_events

### Rewards Service

- reward_rules
- transaction_projections
- reward_ledger
- redemptions
- processed_events
- outbox_events

Choose appropriate primary keys and data types.

Add:

- Foreign keys within service ownership boundaries.
- Unique constraints.
- Indexes for common lookups.
- Timestamp columns.
- Monetary precision.
- Optimistic concurrency where justified.

Avoid cross-service foreign keys.

Implement real repository queries rather than in-memory substitutes.

Provide an ER diagram in Mermaid.

---

# 10. REST API CONTRACT

Implement and document working endpoints.

## Transactions

POST /api/v1/transactions

GET /api/v1/transactions/{id}

GET /api/v1/customers/{id}/transactions

POST /api/v1/transactions/{id}/refund

## Rewards

GET /api/v1/customers/{id}/rewards

GET /api/v1/customers/{id}/rewards/ledger

POST /api/v1/customers/{id}/rewards/redeem

## Administration

GET /api/v1/admin/metrics

GET /api/v1/admin/transactions

GET /api/v1/admin/failed-events

GET /api/v1/admin/reward-rules

Implement secured administrator actions for changing reward rules and running imports.

## System

GET /actuator/health

Use consistent:

- HTTP status codes.
- Validation errors.
- Pagination.
- Sorting.
- Request IDs.
- Error response structures.
- OpenAPI descriptions.

Return HTTP 202 Accepted when a transaction has been accepted for asynchronous processing.

Do not return fictitious reward balances before actual processing completes.

---

# 11. AUTHENTICATION AND AUTHORIZATION

Provide a practical local demo authentication system.

Required roles:

- CUSTOMER
- ADMIN

Enforce authorization in the backend, not only the frontend.

Customers must only access their own records.

Administrators may view system-wide records.

For local demonstrations, provide seeded demo identities with hashed passwords and clearly documented demo credentials.

Never use default demo credentials for a real public deployment.

Keep signing secrets, database passwords, and credentials in environment variables.

Protect administrative import, replay, and reward-rule management endpoints.

Provide explicit security boundaries and document what additional hardening would be necessary for real financial software.

---

# 12. FRONTEND — PROFESSIONAL FINTECH DESIGN

Build a polished, functional, responsive frontend.

Design inspiration:

A modern financial services dashboard, with a navy sidebar, light neutral canvas, restrained purple accents, high-quality typography, clearly structured cards, tables, and charts.

Avoid unnecessary animations, distracting gradients, and generic AI-generated dashboard layouts.

## Customer Portal

Navigation:

- Dashboard
- Transactions
- Rewards Ledger
- Redeem Points
- Profile

### Customer Dashboard

Display:

1. Available reward points.
2. Total earned points.
3. Redeemed points.
4. Transaction count.
5. Rewards earned over time.
6. Reward distribution by category.
7. Recent purchases.
8. Transaction processing statuses.
9. Transaction detail panels.
10. Applied reward rules.

### Transactions Page

Implement:

- Pagination.
- Category filters.
- Transaction search.
- Status filtering.
- Sorting.
- Transaction detail view.

### Rewards Ledger

Display earning, reversal, and redemption history.

### Redeem Points

Implement a working simulated points-redemption workflow.

Verify sufficient balance on the backend.

Do not integrate actual financial transfers or gift-card issuance.

## Admin Portal

Navigation:

- Overview
- Transactions
- Rewards Processing
- Customers
- Reward Rules
- Dataset Replay
- Kafka & System Health
- Reports

### Admin Dashboard

Display:

- Transactions accepted.
- Rewards successfully credited.
- Points issued.
- Failed processing events.
- Duplicate attempts prevented.
- Active customers.
- Processing throughput.
- Transaction volume over time.
- Reward distribution.
- Service health.
- Recent processing activity.

### Dataset Replay Interface

Provide a form to:

- Select an approved imported dataset or fixture.
- Choose replay batch size.
- Configure replay rate.
- Start a replay.
- Inspect progress and errors.

Never expose arbitrary server file access to frontend users.

Do not show invented metrics or pretend a Kafka service is healthy without verification.

## UI Engineering Standards

- Reusable components.
- Strong TypeScript types.
- Accessible forms.
- Keyboard navigation.
- Loading states.
- Empty states.
- Error states.
- Responsive layouts.
- API error boundaries.
- No hardcoded production metrics.
- Proper date and currency formatting.

Use TanStack Query for server state.

Build live pages backed by the actual REST APIs.

---

# 13. DOCKER AND LOCAL INFRASTRUCTURE

Provide a working Docker Compose setup.

Containers:

- PostgreSQL
- Kafka in KRaft mode
- Redis
- Transaction Service
- Rewards Service
- Frontend

Provide health checks and startup dependency handling.

Use named volumes for persistent PostgreSQL and Kafka data where appropriate.

Include:

- Local environment setup.
- Example environment variables.
- Container build files.
- Network configuration.
- Service health checks.
- Database initialization.
- Log inspection instructions.

Expected developer experience:

```bash
cp .env.example .env
docker compose up --build -d
docker compose ps
```

These commands must work after installing prerequisites and configuring required local environment values.

Do not hardcode credentials or secrets in committed files.

---

# 14. AUTOMATED TESTING REQUIREMENTS

Write meaningful tests alongside implementation.

## Unit Tests

Cover:

- Reward calculations.
- Category mappings.
- Rounding rules.
- Transaction validation.
- Idempotency decisions.
- Refund logic.
- Redemption balance checks.
- State transitions.

## Integration Tests

Use Testcontainers for appropriate real infrastructure dependencies.

Cover:

- PostgreSQL persistence.
- Flyway migrations.
- Transaction APIs.
- Kafka publication and consumption.
- Duplicate event delivery.
- Redis cache behavior.
- Service failure recovery.

## End-to-End Tests

Test:

1. Demo user login.
2. Transaction ingestion.
3. Reward processing.
4. Customer dashboard refresh.
5. Reward ledger display.
6. Full refund.
7. Rewards reversal.
8. Admin monitoring.
9. Unauthorized access rejection.

## Performance Tests

Use k6.

Measure:

- Request throughput.
- p50 latency.
- p95 latency.
- p99 latency.
- Error rate.
- Database response behavior.
- Processing backlog under load.

Replay transaction batches at these scales:

- 1,000
- 10,000
- 100,000
- Full dataset when resources permit.

Store actual measured results with machine specifications and test configuration.

Do not fabricate benchmarks.

---

# 15. BUILD VALIDATION AND QUALITY GATES

Every implementation milestone must satisfy these conditions:

1. Code compiles.
2. Relevant tests pass.
3. No unresolved imports.
4. No empty implementation methods.
5. No placeholder API responses.
6. No unexplained failing tests.
7. No credentials committed.
8. No raw transaction dataset committed.
9. Database migrations are repeatable.
10. README instructions match the code.

Run, when applicable:

```bash
mvn clean verify
```

```bash
npm run build
```

```bash
npm run test
```

```bash
python -m pytest
```

```bash
docker compose config
```

```bash
docker compose up --build -d
```

Verify the running services with actual health checks and API calls.

Do not simply say that the application should work.

If Docker, network access, or other tools are unavailable, run all feasible checks, document what was blocked, and provide exact reproduction steps. Never report blocked tests as passed.

---

# 16. CI/CD

Implement GitHub Actions workflows for:

### Backend

- Java setup.
- Maven dependency resolution.
- Compilation.
- Unit tests.
- Integration tests when supported.
- Build artifacts.

### Frontend

- Node setup.
- Dependency installation.
- Type checking.
- Linting.
- Unit tests.
- Production build.

### Data Pipeline

- Python setup.
- Dependency installation.
- Linting.
- Unit tests.
- Fixture validation.

Use supported GitHub Actions versions.

Pin actions or dependencies appropriately and avoid unsafe secret handling.

The CI checks should match the documented local commands.

---

# 17. TECHNICAL DOCUMENTATION

Create professional, useful documentation.

## README.md

Must contain:

- Product overview.
- Business problem.
- Architecture diagram.
- Technology stack.
- Main capabilities.
- Dataset information.
- Local setup.
- Docker instructions.
- Running the demo.
- Running tests.
- API documentation links.
- Screenshots when available.
- Performance results when measured.
- Engineering trade-offs.
- Known limitations.
- Future improvements.

## Architecture Documentation

Include:

- System architecture.
- Component ownership.
- Data flow.
- Event sequence.
- Outbox reliability.
- Rewards processing.
- Error handling.
- Cache consistency.
- Security boundaries.

## Architecture Decision Records

Record important technical decisions, including:

- Why Spring Boot.
- Why PostgreSQL.
- Why Kafka.
- Why transactional outbox.
- Why an immutable rewards ledger.
- Why Redis.
- Why service boundaries were chosen.

Document alternatives and trade-offs, not just decisions.

## PROJECT_PROGRESS.md

Track:

- Current milestone.
- Completed work.
- In-progress tasks.
- Blockers.
- Tests run.
- Known issues.
- Next milestone.

Do not mark a milestone completed until its acceptance criteria pass.

---

# 18. ENGINEERING IMPLEMENTATION PRINCIPLES

Follow these rules:

### Correctness first

Financial calculations and ledger integrity are more important than superficial performance.

### Simple before distributed

Establish a correct transaction and rewards workflow before integrating Kafka and Redis.

### Test before expanding

Add meaningful tests for business logic before introducing new infrastructure.

### Explicit failure behavior

Design what happens when components are unavailable.

### Reproducibility

A new developer must be able to clone the repository, follow the README, and run the demo locally.

### No fabricated work

Never claim performance improvements or other results without measurements.

### Explainability

I must be able to explain every important engineering decision during an interview.

---

# 19. IMPLEMENTATION MILESTONES

Implement in the following order.

## Milestone 0 — Repository and Environment

- Inspect the existing repository.
- Detect Java, Maven, Python, Node, Docker, and Git.
- Verify package manager compatibility.
- Establish the monorepo structure.
- Add basic documentation.
- Create initial configuration.

Acceptance: the repository has valid builds and a reproducible setup path.

## Milestone 1 — Database and Core Domain

- Configure PostgreSQL.
- Implement Flyway migrations.
- Create domain entities and repositories.
- Implement reward calculations.
- Implement basic unit tests.

Acceptance: database migrations and reward calculation tests pass.

## Milestone 2 — Working Transaction API

- Implement transaction submission.
- Add validation.
- Implement transaction persistence.
- Add API error handling.
- Add idempotency enforcement.
- Create API integration tests.

Acceptance: a transaction can be submitted, persisted, and retrieved.

## Milestone 3 — Working Rewards Engine

- Implement category rules.
- Calculate earned points.
- Persist ledger credits.
- Retrieve balances and ledger history.
- Test calculations and duplicates.

Acceptance: customers can retrieve correctly calculated rewards through REST APIs.

## Milestone 4 — Dataset Integration

- Implement Python preprocessing.
- Load a small synthetic fixture.
- Import 1,000 real dataset records when available.
- Implement configurable transaction replay.
- Add import reports.

Acceptance: imported transactions produce correct ledger outcomes.

## Milestone 5 — Event-Driven Processing

- Implement outbox tables.
- Publish events to Kafka.
- Add rewards consumers.
- Ensure idempotent processing.
- Add bounded retries and dead-letter handling.
- Test failure recovery.

Acceptance: duplicate events do not create duplicate credits, and processing survives worker restarts.

## Milestone 6 — Refunds and Redemptions

- Implement full refunds.
- Implement compensating ledger entries.
- Add point redemption.
- Enforce business rules.
- Test concurrent requests.

Acceptance: ledger balances remain mathematically consistent.

## Milestone 7 — Redis and Observability

- Implement balance caching.
- Add safe cache invalidation.
- Add Redis failure fallback.
- Implement health checks.
- Add processing metrics and structured logs.

Acceptance: cached data remains consistent with the chosen consistency contract, and the system remains usable when Redis is unavailable.

## Milestone 8 — Customer Portal

- Implement authentication.
- Implement customer dashboard.
- Connect to real APIs.
- Implement transactions and ledger views.
- Implement redemption UI.
- Add component and end-to-end tests.

Acceptance: a customer can log in and complete the documented demo workflow.

## Milestone 9 — Admin Portal

- Implement administrative overview.
- Show real transaction and rewards metrics.
- Show system status.
- Add reward-rule management.
- Add dataset replay controls.
- Add secure administrative access checks.

Acceptance: an administrator can monitor and operate the local demo from the UI.

## Milestone 10 — Hardening and CI

- Run backend tests.
- Run frontend tests.
- Run integration tests.
- Run replay tests.
- Add GitHub Actions.
- Fix issues found.
- Run performance tests where supported.

Acceptance: automated quality gates pass and real benchmark outputs are recorded.

## Milestone 11 — Documentation and Release

- Finalize README.
- Add architecture diagrams.
- Document the database.
- Document API contracts.
- Add screenshots.
- Record limitations.
- Verify clean local startup.

Acceptance: a reviewer can reproduce the application from the documented instructions.

---

# 20. INSTRUCTIONS FOR AGENT EXECUTION

You must implement the project, not merely describe it.

Follow this workflow:

1. Inspect the current repository and working environment.
2. Create a concise technical implementation plan.
3. Record architectural decisions.
4. Implement the current milestone.
5. Compile and run tests.
6. Fix failures.
7. Verify the functionality.
8. Update documentation.
9. Record milestone progress.
10. Proceed to the next milestone.

Complete milestones sequentially.

Do not generate the entire application as a single giant unverified change.

Do not stop after creating the folder structure.

Do not stop after generating interfaces or example classes.

Do not replace functional APIs with static JSON fixtures.

Do not claim an integration works without exercising it.

Do not delete existing files or overwrite user work without inspecting it first.

Do not run destructive operations against existing databases or Docker volumes without explicit approval.

You may propose Git commit messages after each validated milestone.

Do not push to GitHub, create remote repositories, publish deployments, or expose project data without my explicit approval.

If the environment prevents a milestone from being completed, report the concrete blocker, preserve working changes, and continue with independently testable work where safe.

If context or execution limits prevent completion of all milestones in the current session, finish the current safe milestone and leave a precise handoff in PROJECT_PROGRESS.md.

---

# 21. REQUIRED AGENT REPORTING FORMAT

At the completion of each milestone, report:

## Milestone
Name and completion status.

## Implemented
Actual features and files created or modified.

## Architecture
Important design decisions and reasons.

## Verification
Commands executed and their results.

## Issues
Failures, limitations, and remaining problems.

## Git
Suggested commit message.

## Next
The exact next milestone.

Do not claim that a test passed when it was not executed.

Keep reports concise and technically precise.

---

# 22. FINAL ACCEPTANCE TEST

Before calling RewardStream complete, demonstrate the following workflow:

1. Start the application from a clean local environment.
2. Open the customer dashboard.
3. Log in using a seeded demo customer.
4. Submit a synthetic $120 grocery transaction.
5. Confirm the transaction is accepted.
6. Verify the transaction event is published and processed.
7. Confirm 240 reward points are credited.
8. Submit the exact transaction again.
9. Verify no additional points are credited.
10. Refund the original transaction.
11. Confirm an appropriate reversal entry is recorded.
12. Verify the rewards balance is correct.
13. Open the admin dashboard.
14. Inspect the transaction and processing status.
15. Stop and restart the rewards worker.
16. Verify no duplicate points or missing completed transactions.
17. Run the relevant automated test suites.
18. Document actual test results and any environment limitations.

The final application must use genuine database and backend state throughout this workflow.

---

# 23. START EXECUTION NOW

Begin by inspecting my working directory and existing project files.

Determine whether this is a new repository or an existing implementation.

Do not assume files or configurations already exist.

If the repository is empty, initialize the RewardStream project.

Start with Milestone 0, establish the professional repository foundation, and then implement the first working backend vertical slice.

After verification, continue through the milestones in order.

Use concise progress updates rather than requesting unnecessary confirmation at every routine step.

Only request approval before external publishing, destructive operations, or changes that require my explicit authorization.

**Your primary objective is to deliver a fully functioning, reproducible, professionally engineered RewardStream application—not an incomplete starter template.**