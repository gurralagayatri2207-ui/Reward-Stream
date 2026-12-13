# RewardStream verification · 2026-12-13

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
