# Architecture

`ktor-feature-flags` is a Ktor service plus a client SDK around one pure evaluation core.

## Modules

| Path | Content |
|---|---|
| `Flag.kt` | `Flag`, `Rule`, `RuleType`, `EvaluationContext`. |
| `Evaluator.kt` | Pure rule matching and the stable percentage rollout. |
| `FlagStore.kt` | Thread-safe in-memory store with a capped audit log. |
| `FlagJson.kt` | JSON (de)serialisation of flags, rules, audit entries and errors. |
| `FlagRoutes.kt` | The Ktor REST API (`flagService` / `flagRoutes`). |
| `FlagClient.kt` | The client SDK: fetch once, cache, evaluate locally. |
| `FlagServiceException.kt` | The typed errors with machine-readable codes. |

## Decisions

- **Rollout hash**: FNV-1a 64-bit over `"$flagKey:$userId"`, bucket = hash mod 100. No dependency,
  fast, and stable per user and flag.
- **Rule precedence**: a disabled flag is off for everyone; otherwise any matching rule wins and
  only users matched by no rule fall through to the percentage rollout.
- **Caps**: the store rejects new flags at `maxFlags` (`StoreLimitException`) and evicts the oldest
  audit entry at `maxAuditEntries`; flag keys, rule names, values, lists and rule counts have
  fixed limits, and the rollout inputs are length-capped.
- **Audit**: every create and update appends an immutable entry with the injected clock's timestamp
  and the full resulting flag.
- **Client cache**: the SDK evaluates only what it cached at the last `refresh()`; unknown flags
  are off, and consistency is eventual until the next refresh.
- **Errors**: one base `FlagServiceException` (an `IllegalArgumentException` subclass) with a
  stable `code`; the REST layer maps `flag_not_found` to 404, `invalid_flag` to 400 and
  `store_limit` to 507.
