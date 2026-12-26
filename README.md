# ktor-feature-flags

Ktor feature-flag service with segment rules, gradual percentage rollout, a small Kotlin client SDK and a change audit — for small teams that want feature flags without a SaaS.

## Features

- Targeting rules: attribute equals, in-list and segment. A flag that is disabled is off for everyone; otherwise any matching rule enables it.
- Percentage rollout stable per user: FNV-1a 64-bit hash over `"$flagKey:$userId"`, bucket is the hash modulo 100. The same user and flag always get the same bucket.
- REST API to create, update and read flags; every create and update writes an audit entry. Flags are held in the in-memory `FlagStore`.
- Client SDK that fetches `GET /flags` once, caches the flags and evaluates locally. Unknown flags are off.
- Security notes: [docs/SECURITY.md](docs/SECURITY.md).

## Install

The artifact is not on Maven Central yet. Clone the repository next to your project and include its build:

```kotlin
// settings.gradle.kts
includeBuild("../u1312-ktor-feature-flags")

// build.gradle.kts
dependencies {
    implementation("io.github.trysac:ktor-feature-flags:0.1.0")
}
```

## Usage

The server installs `flagService`; the client needs an `HttpClient` with JSON content negotiation installed by the caller.

```kotlin
import io.github.trysac.ktor_feature_flags.*
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer

val store = FlagStore()
embeddedServer(CIO, port = 8080) { flagService(store) }.start(wait = true)
val sdk = FlagClient(client, "http://localhost:8080") // client has kotlinx JSON ContentNegotiation
sdk.refresh()
val enabled = sdk.isEnabled("checkout-v2", EvaluationContext("user-42", mapOf("plan" to "pro"), setOf("beta")))
```

## REST API

| Method | Path | Effect |
|---|---|---|
| GET | `/flags` | List every flag. |
| GET | `/flags/{key}` | Read one flag; 404 with `code: flag_not_found` when unknown. |
| POST | `/flags` | Create a flag; 201, or 400 with `code: invalid_flag`; 507 with `code: store_limit` at the store cap. |
| PUT | `/flags/{key}` | Update a flag; 200, or 404 with `code: flag_not_found`; every update appends an audit entry. |
| GET | `/audit` | Audit entries (oldest first), capped at the store's audit limit. |

Malformed request bodies also return 400 with `code: invalid_flag`. Unknown JSON fields are ignored by the installed content negotiation.

## Public API and limits

- `Evaluator.ruleMatches(rule, context)` evaluates `ATTRIBUTE_EQUALS`, `IN_LIST` and `SEGMENT` rules.
- `Evaluator.rolloutBucket(flagKey, userId)` returns a stable bucket from 0 until 100. Each input is limited to 1024 characters; longer input throws `InvalidFlagException`.
- `Evaluator.isEnabled(flag, context)` returns false for a disabled flag, true when any rule matches, otherwise compares the rollout bucket with `rolloutPercent`.
- `FlagStore(maxFlags = 1_000, maxAuditEntries = 1_000, clock = { System.currentTimeMillis() })` is thread-safe. Both caps must be within 1..100_000. `create`, `update`, `get`, `list` and `audit` throw `InvalidFlagException` (`invalid_flag`), `FlagNotFoundException` (`flag_not_found`) or `StoreLimitException` (`store_limit`) as documented in the code.
- Flag keys match `[A-Za-z0-9._-]{1,128}`. Rule attributes and segment names match `[A-Za-z0-9._-]{1,64}`. Rule values are at most 256 characters. An in-list rule has 1..100 values; a flag has at most 20 rules; `rolloutPercent` is 0..100.
- `FlagClient(client, baseUrl = "")` exposes `refresh()`, `cachedFlags()` and `isEnabled(key, context)`. `isEnabled` performs no I/O and returns false for a flag not in the cache.
- `FlagJson` serialises and parses the REST wire format; `rolloutPercent` defaults to 100 and `rules` defaults to an empty list when omitted.

## How to verify

```bash
java scripts/Gradle.java test
java scripts/Check.java
```

## License

MIT — see [LICENSE](LICENSE).
