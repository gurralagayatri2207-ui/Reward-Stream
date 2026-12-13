# RewardStream final local audit

13 December 2026 · Local working tree on backup

## Decision

The tested local build is suitable for a simulated demo. Production readiness and safe branch integration remain unproven. The main release concerns are divergent histories, compatibility with populated V1 databases, operational safeguards and the absence of automated reconciliation.

## Branch comparison

Read-only remote checks confirmed origin/main at 37a523d and origin/backup at 5972979. The local backup ref matched origin/backup. The latter is a root commit. Git found no merge base, so the comparison uses the two trees directly. It cannot identify an intentional removal or a change sequence from main. See the [70-file inventory](branch-diff.md) for every path and line count.

| Area | Committed differences from main to backup |
|---|---|
| Overall | 19 added, 39 deleted and 12 modified files. 1,348 lines added and 3,636 removed. The three restored Maven Wrapper files are staged locally and match main, leaving 67 pre-audit working-tree differences. |
| Build | Three Maven modules, two Boot entry points, JPA schema validation and Failsafe integration tests gave way to one JDBC runtime. The root POM compiles rewards-service Java and tests and packages both migration directories. Java sources added under transaction-service will not compile automatically. |
| Contracts | shared-contracts, versioned event records and their validation tests are absent. Internal PURCHASE records carry a transaction reference. Existing consumers of the earlier contract would require adaptation. |
| Transactions | The entity/repository layer, explicit status graph and optimistic entity locking were removed. The new system uses conditional updates, SQL transactions and advisory locks. It increments version on state writes without a general compare-and-set API. |
| Rewards | Pure reward math and V1 SQL survived. JPA ledger factories, projection and rule repositories and persistence tests were removed. New V2 constraints and JDBC paths implement the current workflow. |
| Product | The new REST, security and browser code supports a simulation. The removed SPEC.md described a broader versioned API, refunds, administrative operations and monitoring. Its plans were not all implemented on main. |
| Tooling | Documentation, agent notes, changelog, Make targets, environment example, Compose and pipeline HMAC checks changed. CI, a browser smoke test and a Windows launcher were added. Existing short HMAC secrets will fail the new length check. Replacing a secret changes customer pseudonyms. |

Main contains 36 JUnit test methods by source count. This is not a test run. Seven calculator tests survived unchanged. Backup initially ran those seven and six new tests. The six audit additions bring this build to 19. They do not replace every original contract, transition or persistence assertion.

## Findings and local fixes

| Priority | Evidence | Action |
|---|---|---|
| High | A pending event referencing a REFUNDED source row added 10 points in the new integration test. The old worker read no status and ignored the result of the conditional acknowledgment. | Lock the purchase row through processing, permit new credits only for PENDING_REWARDS, acknowledge already credited replays without another write, and route ineligible states through bounded failure handling. There is no public refund endpoint. |
| High | A correctly signed token with the expected issuer and admin scope but no expiry returned 200. This requires a trusted signer or compromised signing key. The regular login issuer already sets an expiry. | Require exp in addition to signature, issuer and timestamp checks. Regression now expects 401. |
| Medium | Registration with an embedded NUL in displayName reached PostgreSQL and produced 500. | Reject NUL before persistence for customer names, merchant names and external references. Registration regression now expects 400. |
| Medium | The packaged Tomcat 10.1.55 is in published affected ranges, including CVE-2026-101356. Exposure depends on server configuration. | Pinned the embedded family to 10.1.62 and checked core, EL and WebSocket jars. See [Apache Tomcat security advisories](https://tomcat.apache.org/security-10.html). The 10.1.62 TLS-PSK clustering advisory concerns an integration this app does not configure. |
| Medium | The repository lost the unknown-customer FK test and neither the current API precheck nor HTTP 404 proves a database constraint. | Recreated foreign_key_requires_known_customer in ApiTest using a valid merchant and a direct JDBC insert. Asserted SQLSTATE 23503 and transactions_customer_id_fkey. Also tested redemption ownership at the DB boundary. |
| Medium | The launcher used a workstation-specific Maven fallback. CI used system Maven. The staged Unix wrapper has mode 100644 and the checkout used CRLF. | Invoke the wrapper from PowerShell and via sh on Linux. Restore wrapper line-ending rules, document Windows commands and stop MockMvc from printing test credentials on assertion failures. |

## Database, transactions and delivery

- V1 migrations are identical across the two trees. Transaction FKs cover customers, merchants and transaction_idempotency. V2 adds the account customer FK, unique customer ownership, role check and outbox states. Rewards uses a rule FK and composite customer/reference FKs for projections and redemptions. No cross-database FKs were added.
- The old foreign-key test belonged to TransactionPersistenceIT, removed with all nine methods in that class. Copying it unchanged would require the removed JPA classes and runner. The replacement exercises the same invariant against the migrated PostgreSQL database and verifies the exact failure.
- Purchase, fingerprint and source event commit together. Global purchase keys use a canonical amount and fingerprint. Unique external IDs give a second boundary. Redemption keys are customer-specific. A transaction-scoped lock serializes balance mutations per customer. The balance is read after lock acquisition at READ COMMITTED. Concurrent spending and replay passed.
- Consumer marker, projection and credit share a rewards transaction. The source commit is separate. A retry can occur after the rewards commit. Testing now restores both source flags to pending to exercise this window, followed by an already-credited replay. Worker tests cover missing-rule rollback, zero points and five failures. They advance due times manually and do not measure real-time backoff.
- Delivery uses SKIP LOCKED, with 1, 2, 4 and 8 second retry delays and a DEAD state on the fifth recorded failure. A source outage can roll back attempts. Processing order and eventual success are not guaranteed. A DEAD row can coexist with a committed credit. Reconcile before manual replay.

## Security and operational review

- Login uses BCrypt cost 12, a dummy hash for unknown accounts and a 72-byte input cap. Signed HS256 bearer tokens last 15 minutes. The service is stateless and uses an Authorization header. The browser keeps tokens in memory. HTTP authorization separates admin writes from customer access and customer history is scoped by the signed customer claim. Tests cover missing and invalid tokens, denied roles, ownership, registration field rejection, pagination bounds, fractional points and missing idempotency headers.
- Query values are bound. Sort direction is allowlisted and paging numbers are bounded by typed inputs. Public account fields exclude password hashes. Error responses avoid SQL and stack traces. DTOs, extra-field rejection and database constraints provide separate checks. Unknown status or type filters currently yield empty results.
- No live credential was identified in reviewed configuration, fixtures, staged wrappers or application code. Pattern checks across seven reachable commits found no recognized private-key headers, AWS access key IDs, GitHub token patterns or credential-bearing PostgreSQL URLs. This is a limited text review. Local ignored files, external CI logs and all possible token formats are outside that assurance.
- GitHub Actions runs on pushes and pull requests with read-only contents permission. It covers Java 21, PostgreSQL Testcontainers, Python 3.13, standalone Java, JavaScript syntax and Compose configuration. GitHub-hosted execution was not triggered. The workflow does not run a browser, install a dedicated vulnerability scanner or test Windows. Actions use moving major tags and pytest has no upper version bound.

## Remaining risks in priority order

1. **Branch and data compatibility.** Reconcile the removed modules, specification and test coverage deliberately before integration. Rehearse V2 on a protected copy of real V1 data. Missing projections, orphan ledger references and unsupported categories can fail migration. Migrating two databases is not one atomic operation.
2. **Production security.** Local Compose shares the PostgreSQL initialization user with both application pools. Separate migration and runtime privileges before exposure. Add TLS, login throttling, rotation, revocation and administrative auditing. Keep the signing key unique to this issuer. There is no audience restriction or per-request role refresh. A changed bootstrap password does not update an existing admin hash.
3. **Financial reconciliation.** A projection conflict is treated as completed work. A manually imported or inconsistent projection could suppress a credit. Reference FKs do not enforce the numerical equality of a debit with its redemption, nor does a direct SQL writer participate in the service lock protocol. Keep writes restricted. Add consistency checks and backlog alerts. Do not edit existing ledger entries.
4. **Recovery and load.** No automated production recovery, full process-kill simulation, populated upgrade, sustained contention test or failover drill was performed. A real crash can occur between commits. Source row locks span the rewards transaction. Recovery SQL in the verification guide is for manual review and was not executed.
5. **Dependencies and features.** Targeted advisory review is not comprehensive software composition analysis. Plan a supported Spring upgrade, a dependency inventory and continuous scanning. Refund processing, payout settlement, pipeline ingestion and the former versioned contract remain outside this build.

## Reproduction

See [verification instructions](testing/verification.md) and [run record](../PROJECT_PROGRESS.md). Findings apply to the local working tree. No commit, merge, push, deployment or branch deletion was performed.
