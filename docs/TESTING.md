# Testing

## Running

```sh
java scripts/Gradle.java test   # JUnit 5 and jqwik tests
java scripts/Check.java         # every gate, as CI and the factory run it
```

## Test files

Tests live in `src/test/kotlin/io/github/trysac/ktor_feature_flags/`.

- `EvaluatorTest.kt` covers attribute-equals, in-list and segment matching; disabled flags; matching rules overriding the rollout; stable buckets in 0 until 100; rejection of oversized hash inputs; rollout coverage at 100 and 0 percent; and near-target coverage for 50 and 10 percent over 10,000 users.
- `FlagClientTest.kt` runs against the Ktor test host. It checks that the client cache starts empty, `refresh()` loads flags, local evaluation handles segment rules and a 50 percent rollout, unknown flags are off, and a refresh sees an update. It counts 1,000 users for the rollout case.
- `FlagJsonTest.kt` covers flag and rule round trips, defaults, typed parse errors for missing fields, wrong field types, unknown rule types and non-object rules, and audit and error JSON with codes and timestamps.
- `FlagStoreTest.kt` covers create, read, list and audit; update audit entries; unknown flags; duplicate creates; key changes; update of a missing flag; validation limits for keys, rollout percentages, rule counts, rule names, values and in-list sizes; the store cap; audit eviction at the cap; and constructor cap validation.
- `RolloutPropertiesTest.kt` uses jqwik properties to check that buckets are stable and in range and that evaluation is deterministic for generated flag keys, user ids, enabled values and percentages.
- `ServerApiTest.kt` runs the REST API on the Ktor test host: create, read, update, list and audit; 404 with `flag_not_found` for an unknown flag; and 400 for duplicate creates, malformed bodies and wrong field types.
- `TextPropertiesTest.kt` uses jqwik properties to check that normalizing non-blank input twice changes nothing and that the output has no surrounding whitespace.
- `TextTest.kt` uses parameterized JUnit 5 tests to check trimming and lower-casing, and blank-input rejection with `BlankInputException`.

## Policy

- Tests exercise the public API and assert returned values, thrown exception types and exception messages.
- Tests are deterministic: they inject fixed clocks into `FlagStore` and use the Ktor test host instead of a live server or remote service.
- jqwik `@Property` tests state invariants; JUnit 5 tests cover examples and error paths.
