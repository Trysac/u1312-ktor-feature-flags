package io.github.trysac.ktor_feature_flags

/** Kind of a targeting rule attached to a flag. */
public enum class RuleType {
    /** Enables the flag when an attribute equals a value. */
    ATTRIBUTE_EQUALS,

    /** Enables the flag when an attribute is one of several values. */
    IN_LIST,

    /** Enables the flag when the user belongs to a segment. */
    SEGMENT,
}

/** A single targeting rule of a [Flag]; [type] decides which fields are meaningful. */
public data class Rule(
    /** Rule kind. */
    public val type: RuleType,
    /** Attribute name for [RuleType.ATTRIBUTE_EQUALS] and [RuleType.IN_LIST]. */
    public val attribute: String = "",
    /** Expected value for [RuleType.ATTRIBUTE_EQUALS]. */
    public val value: String? = null,
    /** Allowed values for [RuleType.IN_LIST]. */
    public val values: List<String> = emptyList(),
    /** Segment name for [RuleType.SEGMENT]. */
    public val segment: String = "",
)

/** A feature flag with optional targeting rules and a percentage rollout. */
public data class Flag(
    /** Stable identifier of the flag, `[A-Za-z0-9._-]{1,128}`. */
    public val key: String,
    /** Master switch; a disabled flag is off for everyone. */
    public val enabled: Boolean,
    /** Targeting rules; any match enables the flag regardless of the rollout. */
    public val rules: List<Rule> = emptyList(),
    /** Percentage of users (0..100) served when no rule matches. */
    public val rolloutPercent: Int = 100,
)

/** Everything known about the user an evaluation runs for. */
public data class EvaluationContext(
    /** Stable user identifier; also the rollout hash input. */
    public val userId: String,
    /** User attributes referenced by attribute rules. */
    public val attributes: Map<String, String> = emptyMap(),
    /** Segments the user belongs to, referenced by segment rules. */
    public val segments: Set<String> = emptySet(),
)
