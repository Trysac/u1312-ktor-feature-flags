package io.github.trysac.ktor_feature_flags

/** Kind of change recorded in the audit log. */
public enum class AuditAction {
    /** A flag was created. */
    CREATE,

    /** A flag was updated. */
    UPDATE,
}

/** One immutable audit entry: what changed, when, and the full resulting flag. */
public data class AuditEntry(
    /** Wall-clock time of the change, taken from the store's injected clock. */
    public val timestampMillis: Long,
    /** Kind of change. */
    public val action: AuditAction,
    /** Key of the changed flag. */
    public val flagKey: String,
    /** Full flag state after the change. */
    public val flag: Flag,
)

/** Thread-safe in-memory flag store with a capped audit log. */
public class FlagStore(
    private val maxFlags: Int = DEFAULT_MAX_FLAGS,
    private val maxAuditEntries: Int = DEFAULT_MAX_AUDIT_ENTRIES,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val lock = Any()
    private val flags = LinkedHashMap<String, Flag>()
    private val auditLog = ArrayDeque<AuditEntry>()

    init {
        require(maxFlags in 1..MAX_CAP) { "maxFlags must be within 1..$MAX_CAP" }
        require(maxAuditEntries in 1..MAX_CAP) { "maxAuditEntries must be within 1..$MAX_CAP" }
    }

    /**
     * Stores a new flag and appends a CREATE audit entry.
     *
     * @throws InvalidFlagException when the flag fails validation or the key already exists
     * @throws StoreLimitException when the store already holds [maxFlags] flags
     */
    public fun create(flag: Flag): Flag {
        validate(flag)
        return synchronized(lock) {
            if (flags.containsKey(flag.key)) {
                throw InvalidFlagException("flag already exists: ${flag.key}")
            }
            if (flags.size >= maxFlags) {
                throw StoreLimitException("flag store is full ($maxFlags entries)")
            }
            flags[flag.key] = flag
            appendAudit(AuditAction.CREATE, flag)
            flag
        }
    }

    /**
     * Replaces the flag stored under [key] and appends an UPDATE audit entry.
     *
     * @throws InvalidFlagException when the flag fails validation or its key differs from [key]
     * @throws FlagNotFoundException when no flag is stored under [key]
     */
    public fun update(
        key: String,
        flag: Flag,
    ): Flag {
        validate(flag)
        if (flag.key != key) {
            throw InvalidFlagException("flag key cannot change: expected $key but was ${flag.key}")
        }
        return synchronized(lock) {
            if (!flags.containsKey(key)) {
                throw FlagNotFoundException(key)
            }
            flags[key] = flag
            appendAudit(AuditAction.UPDATE, flag)
            flag
        }
    }

    /**
     * Reads one flag.
     *
     * @throws FlagNotFoundException when no flag is stored under [key]
     */
    public fun get(key: String): Flag =
        synchronized(lock) {
            flags[key] ?: throw FlagNotFoundException(key)
        }

    /** Snapshot of every stored flag, in creation order. */
    public fun list(): List<Flag> =
        synchronized(lock) {
            flags.values.toList()
        }

    /** Snapshot of the audit log, oldest entry first. */
    public fun audit(): List<AuditEntry> =
        synchronized(lock) {
            auditLog.toList()
        }

    private fun appendAudit(
        action: AuditAction,
        flag: Flag,
    ): AuditEntry {
        val entry = AuditEntry(clock(), action, flag.key, flag)
        auditLog.addLast(entry)
        while (auditLog.size > maxAuditEntries) {
            auditLog.removeFirst()
        }
        return entry
    }

    /** Constants and validation helpers shared by every [FlagStore]. */
    public companion object {
        /** Default cap on stored flags; new flags are rejected at the cap. */
        public const val DEFAULT_MAX_FLAGS: Int = 1_000

        /** Default cap on audit entries; the oldest entry is evicted first. */
        public const val DEFAULT_MAX_AUDIT_ENTRIES: Int = 1_000

        /** Hard upper bound for both caps, so no caller can request an unbounded store. */
        private const val MAX_CAP = 100_000

        /** Allowed rollout percentage range. */
        private const val MIN_PERCENT = 0
        private const val MAX_PERCENT = 100

        /** Validation limits for keys, names, values, lists and rule counts. */
        private const val MAX_KEY_LENGTH = 128
        private const val MAX_NAME_LENGTH = 64
        private const val MAX_VALUE_LENGTH = 256
        private const val MAX_LIST_SIZE = 100
        private const val MAX_RULES = 20

        private val KEY_PATTERN = Regex("[A-Za-z0-9._-]{1,$MAX_KEY_LENGTH}")
        private val NAME_PATTERN = Regex("[A-Za-z0-9._-]{1,$MAX_NAME_LENGTH}")

        private fun validate(flag: Flag) {
            val error = flagError(flag)
            if (error != null) {
                throw InvalidFlagException(error)
            }
            flag.rules.forEach(::validateRule)
        }

        private fun flagError(flag: Flag): String? =
            when {
                !KEY_PATTERN.matches(flag.key) -> {
                    "invalid flag key (max $MAX_KEY_LENGTH chars of A-Z a-z 0-9 . _ -)"
                }

                flag.rolloutPercent !in MIN_PERCENT..MAX_PERCENT -> {
                    "rolloutPercent must be within $MIN_PERCENT..$MAX_PERCENT"
                }

                flag.rules.size > MAX_RULES -> {
                    "too many rules (max $MAX_RULES)"
                }

                else -> {
                    null
                }
            }

        private fun validateRule(rule: Rule) {
            ruleError(rule)?.let { throw InvalidFlagException(it) }
        }

        private fun ruleError(rule: Rule): String? =
            when (rule.type) {
                RuleType.ATTRIBUTE_EQUALS -> {
                    nameError(rule.attribute)
                        ?: when {
                            rule.value == null -> "attribute rule needs a value"
                            else -> valueError(rule.value)
                        }
                }

                RuleType.IN_LIST -> {
                    when {
                        rule.values.isEmpty() -> {
                            "in-list rule needs at least one value"
                        }

                        rule.values.size > MAX_LIST_SIZE -> {
                            "in-list rule accepts at most $MAX_LIST_SIZE values"
                        }

                        else -> {
                            nameError(rule.attribute)
                                ?: rule.values.firstNotNullOfOrNull(::valueError)
                        }
                    }
                }

                RuleType.SEGMENT -> {
                    nameError(rule.segment)
                }
            }

        private fun nameError(name: String): String? =
            if (!NAME_PATTERN.matches(name)) {
                "invalid name field (max $MAX_NAME_LENGTH chars of A-Z a-z 0-9 . _ -)"
            } else {
                null
            }

        private fun valueError(value: String): String? =
            if (value.length > MAX_VALUE_LENGTH) {
                "rule value too long (max $MAX_VALUE_LENGTH chars)"
            } else {
                null
            }
    }
}
