# Project record

## Objective

Ktor feature-flag service with segment rules, gradual percentage rollout, a client SDK and change audit. Public open-source Kotlin library `io.github.trysac:ktor-feature-flags`, package `io.github.trysac.ktor_feature_flags`, MIT licensed, Kotlin 2 on Java >= 21.

## Scope

In scope:

- Rule evaluation for attribute equals, in-list and segment rules, with tests for each rule type.
- Percentage rollout stable per user: FNV-1a 64-bit hash of flag key and user id, bucket = hash modulo 100, tested over many users.
- In-memory `FlagStore` with validation limits, thread-safe access and a capped audit log that records every create and update.
- REST API to create, update and read flags, plus `GET /audit`, with typed errors mapped to HTTP status codes.
- Client SDK `FlagClient` that fetches flags once, caches them and evaluates locally, tested against the Ktor test host.
- JSON wire format via `FlagJson`.
- Tests using JUnit 5, jqwik properties, and the Ktor test host; no live model or remote service calls.

Out of scope:

- Persistent storage, external databases/caches, replication and multi-instance synchronization.
- Integration with a SaaS feature-flag provider.
- Authentication, authorization, tenant isolation and an admin UI.
- Flag deletion or rollback endpoints.
- Package-registry upload; publishing metadata, build and dry run may be prepared, but no upload is part of this project.

## Timeline

| Date | Event |
|---|---|
| 2026 | Repository created from the factory utility template. |

## Effort metrics

Measured values only; a value that has not been measured stays "pending measurement".

| Metric | Value |
|---|---|
| Tokens (input / output) | 1143894 / 422853 |
| Hours (human) | pending measurement |
| Cost (USD) | 1.9723 |

## Factory run u1312 (measured from API usage)

| Date (UTC) | Phase | Model | Batch | Input | Output | Cache write | Cache read | Cost (USD) |
|---|---|---|---|---|---|---|---|---|
| 2026-12-16 | generation | deepseek-v4.1-flash-1017 | yes | 5029 | 3720 | 0 | 0 | 0.0060 |
| 2026-12-16 | generation | glm-5.3 | yes | 5029 | 0 | 0 | 0 | 0.0070 |
| 2026-12-16 | generation | glm-5.3 | yes | 5029 | 0 | 0 | 0 | 0.0070 |
| 2026-12-16 | generation | glm-5.3 | yes | 5029 | 0 | 0 | 0 | 0.0070 |
| 2026-12-16 | generation | glm-5.3 | yes | 4902 | 128000 | 0 | 0 | 0.5701 |
| 2026-12-16 | generation | glm-5.3 | yes | 4902 | 67525 | 0 | 0 | 0.3040 |
| 2026-12-16 | generation | glm-5.3 | yes | 4902 | 68593 | 0 | 0 | 0.3087 |
| 2026-12-16 | generation | glm-5.3 | yes | 38 | 73147 | 0 | 4864 | 0.3232 |
| 2026-12-17 | generation | glm-5.3 | yes | 5232 | 38084 | 0 | 0 | 0.1749 |
| 2026-12-17 | fix-1 | glm-5.3 | no | 62024 | 6561 | 0 | 114240 | 0.1454 |
| 2026-12-17 | audit | deepseek-v4.1-flash-1017 | no | 217120 | 27025 | 0 | 688512 | 0.1017 |
| 2026-12-17 | docs | deepseek-v4.1-flash-1017 | no | 17042 | 10198 | 0 | 0 | 0.0174 |

Total: $1.9723. Prices: huawei line, as measured by its adapter. Providers serve the current version of each model id, so the date tells which version answered; versions, launch stages and price sources per line are in the factory's model register (docs/MODELS.md).

### Run summary

| Field | Value |
|---|---|
| Configuration | config-3 |
| Generation model | glm-5.3 |
| Generation effort | low |
| Fix rounds | 1 |
| Elapsed (queue to ready) | 1861.5 min |

| Round | Gate results |
|---|---|
| 0 | format ok, lint failed |
| 1 | format ok, lint ok, semgrep ok, tests ok, docs ok, secrets ok, audit ok, osv ok |
