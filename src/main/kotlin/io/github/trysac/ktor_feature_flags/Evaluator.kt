package io.github.trysac.ktor_feature_flags

/** Pure rule matching and stable percentage rollout, independent of storage and transport. */
public object Evaluator {
    /** Number of rollout buckets; a bucket is the hash result modulo this value. */
    private const val BUCKETS = 100

    /** Per-input length cap of the rollout hash. */
    private const val MAX_HASH_INPUT_LENGTH = 1024

    /** FNV-1a 64-bit offset basis and prime. */
    private const val FNV_OFFSET_BASIS = 0xcbf29ce484222325UL
    private const val FNV_PRIME = 0x100000001b3UL

    /**
     * Returns whether [rule] matches [context]: attribute equals, in-list or segment.
     *
     * @throws InvalidFlagException never; matching is total over the rule kinds
     */
    public fun ruleMatches(
        rule: Rule,
        context: EvaluationContext,
    ): Boolean =
        when (rule.type) {
            RuleType.ATTRIBUTE_EQUALS -> context.attributes[rule.attribute] == rule.value
            RuleType.IN_LIST -> context.attributes[rule.attribute] in rule.values
            RuleType.SEGMENT -> rule.segment in context.segments
        }

    /**
     * Stable bucket (0 until 100) of a user for a flag: FNV-1a 64-bit over `"$flagKey:$userId"`.
     *
     * @throws InvalidFlagException when either input exceeds [MAX_HASH_INPUT_LENGTH] characters
     */
    public fun rolloutBucket(
        flagKey: String,
        userId: String,
    ): Int {
        if (flagKey.length > MAX_HASH_INPUT_LENGTH || userId.length > MAX_HASH_INPUT_LENGTH) {
            throw InvalidFlagException("rollout inputs are limited to $MAX_HASH_INPUT_LENGTH chars each")
        }
        var hash = FNV_OFFSET_BASIS
        for (byte in "$flagKey:$userId".encodeToByteArray()) {
            hash = (hash xor byte.toULong()) * FNV_PRIME
        }
        return (hash % BUCKETS.toULong()).toInt()
    }

    /**
     * Evaluates [flag] for [context]: a disabled flag is off, any matching rule wins, otherwise
     * the percentage rollout decides.
     */
    public fun isEnabled(
        flag: Flag,
        context: EvaluationContext,
    ): Boolean =
        flag.enabled &&
            (
                flag.rules.any { ruleMatches(it, context) } ||
                    rolloutBucket(flag.key, context.userId) < flag.rolloutPercent
            )
}
