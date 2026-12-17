package io.github.trysac.ktor_feature_flags

/**
 * Base error of this library; every failure carries a stable machine-readable [code].
 *
 * Subclasses are `IllegalArgumentException` types: invalid input is rejected, never returned as
 * null or a sentinel value.
 */
public open class FlagServiceException(
    message: String,
    public val code: String,
) : IllegalArgumentException(message)

/** Thrown when a flag key is unknown to the store. */
public class FlagNotFoundException(
    key: String,
) : FlagServiceException("flag not found: $key", ERROR_CODE) {
    /** Holds the machine-readable code of every [FlagNotFoundException]. */
    public companion object {
        /** Machine-readable code of every [FlagNotFoundException]. */
        public const val ERROR_CODE: String = "flag_not_found"
    }
}

/** Thrown when a submitted flag or rule violates a validation limit. */
public class InvalidFlagException(
    message: String,
) : FlagServiceException(message, ERROR_CODE) {
    /** Holds the machine-readable code of every [InvalidFlagException]. */
    public companion object {
        /** Machine-readable code of every [InvalidFlagException]. */
        public const val ERROR_CODE: String = "invalid_flag"
    }
}

/** Thrown when the in-memory store reached its flag cap. */
public class StoreLimitException(
    message: String,
) : FlagServiceException(message, ERROR_CODE) {
    /** Holds the machine-readable code of every [StoreLimitException]. */
    public companion object {
        /** Machine-readable code of every [StoreLimitException]. */
        public const val ERROR_CODE: String = "store_limit"
    }
}
