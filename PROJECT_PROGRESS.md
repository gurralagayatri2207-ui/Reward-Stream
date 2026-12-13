# RewardStream verification · 2026-12-13

## Final branch audit

See [findings and remaining risks](docs/final-audit.md) and the [committed file comparison](docs/branch-diff.md). The latest checks supersede the initial build results below.

- Confirmed remote branch tips and compared all 70 changed paths. The staged wrappers match origin/main. No remote writes.
- Before fixes, three new assertions failed for a stale refund event, a signed JWT without exp and a display name containing NUL. The direct foreign-key regression already passed.
- After fixes, `.\mvnw.cmd clean verify` passed 19 tests with zero failures, errors or skips on JDK 21 and Maven 3.9.16. Both PostgreSQL 16 containers applied V1 and V2. The separate ApiTest invocation passed all 10 tests. The packaged jar contains Tomcat 10.1.62.
- The Windows launcher passed in an isolated copy using alternate loopback ports. Health returned UP and the headless Chromium flow passed. Temporary Docker resources and generated credentials were removed.
- Pytest passed 14 checks and javac with SmokeCheck passed 12. JavaScript syntax and Compose configuration passed. This host has no standalone Make or Maven command on PATH. Used PowerShell equivalents and the restored wrapper. GitHub-hosted CI, manual recovery and populated database upgrades remain unverified.

## Initial build record

The initial assessment is in [docs/gap-report.md](docs/gap-report.md). The local worktree had no Git history available as a baseline. Source changes remain local.

## Checks executed

| Check | Observed result |
|---|---|
| javac and SmokeCheck, equivalent to make test-domain | 12 checks passed |
| Python 3.14 and pytest with a dedicated local temporary directory | 14 tests passed after HMAC validation change |
| Maven verify with JDK 21 and Windows root certificates | 13 tests passed, zero skipped, executable jar packaged |
| PostgreSQL 16 Testcontainers | Both V1 and V2 migration sets applied in the MVC suite. Verified rollback, replay, concurrent debit, zero earn, retry, dead letter and access control |
| Compose config and isolated startup | App and PostgreSQL healthy |
| node --check on app.js | Passed |
| docs/testing/browser.cjs against Compose | Passed admin and customer flow including polling, history, 20 earned, 5 redeemed, 15 remaining and mobile width check |

## Environment and remaining checks

- Make and Maven were absent from PATH. Used the equivalent direct test commands and Maven 3.9.16 installed under the user's Maven tools folder. Default Maven trust failed until configured for Windows roots. Python's default temporary directory denied access.
- The first PostgreSQL connection rejected the host timezone alias. The runtime now sets UTC. The first redirected launcher test interpreted a Mockito warning as a PowerShell error. Native command exit codes are now checked explicitly.
- GitHub-hosted CI, production deployment, failover, load testing, manual recovery SQL and upgrades of populated legacy databases have not been exercised. The browser test uses disposable accounts. No real card processing or payout integration.
- See [README](README.md) for setup, delivery guarantees, API and production limitations.
