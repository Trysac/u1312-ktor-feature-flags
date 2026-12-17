# Security notes

## Threat model

This document covers the code in package `io.github.trysac.ktor_feature_flags`.

Defended:

- Flag input is validated before storage: key `[A-Za-z0-9._-]{1,128}`, rule attribute and segment names `[A-Za-z0-9._-]{1,64}`, rule values at most 256 characters, in-list rules with 1..100 values, at most 20 rules per flag, and `rolloutPercent` within 0..100. Violations throw `InvalidFlagException` (`invalid_flag`) and the REST layer returns 400.
- The store caps flags and audit entries. `FlagStore(maxFlags, maxAuditEntries)` accepts caps in 1..100_000 with defaults of 1_000. Creating a flag at `maxFlags` throws `StoreLimitException` (`store_limit`); the REST layer returns 507. The audit log evicts the oldest entry when `maxAuditEntries` is reached.
- Rollout hashing rejects a flag key or user id longer than 1024 characters with `InvalidFlagException`.
- Unknown flag reads and updates throw `FlagNotFoundException` (`flag_not_found`), mapped to 404. Duplicate creates and attempts to change a flag key during update throw `InvalidFlagException`.
- JSON parsing uses kotlinx.serialization `JsonObject` field checks; missing fields, wrong field types and unknown rule types throw `InvalidFlagException`. Malformed request bodies are mapped to 400 with `code: invalid_flag`. The code does not use Java `ObjectInputStream`.
- `FlagClient.isEnabled` returns false for unknown flags and performs no I/O. The cache changes only on `refresh()`.

Not defended:

- No authentication or authorization. `/flags` and `/audit` are open to any caller that can reach the server. There are no API keys, roles or tenant isolation.
- No TLS configuration or enforcement. The caller supplies the Ktor server engine and `HttpClient` and must configure TLS.
- No rate limiting, request body size limit or per-caller quota. The store caps the number of stored flags and audit entries, not request volume or concurrent callers.
- No persistence or durability. Flags and audit entries live in memory and are lost on restart. There is no backup, replication or cross-instance consistency.
- No tamper-evident audit. Audit entries are immutable data in memory, but an operator with process access can read or alter memory; there is no signature or external log sink.
- No flag deletion or rollback endpoint.
- Client cache consistency is eventual until the next `refresh()`.

## Publishing

Publishing metadata, build and dry run may be prepared; no upload is performed by this repository. Releases are git tags. A Maven Central namespace account and signing key are never stored in the repository.

To report a vulnerability, use the repository's private security advisory channel.
