# Stable percentage rollout from a hash of flag key and user id

Status: accepted (generated, pending human review)

## Context

Gradual rollout must give every user the same answer across evaluations and servers, without storing per-user assignments and without adding a crypto dependency to the library.

## Decision

Compute an FNV-1a 64-bit hash over the string "flagKey:userId" and use hash mod 100 as the user's bucket; a user is served when the bucket is below the flag's rolloutPercent. Matching rules override the rollout; a disabled flag is off for everyone.

## Consequences

No storage or extra dependency; evaluation is deterministic and stable everywhere. Bucket boundaries are fixed, so changing a flag key or user id re-buckets users, and the distribution is approximately uniform but not cryptographic. Inputs are length-capped and the in-memory store and audit log have max-entry policies.
