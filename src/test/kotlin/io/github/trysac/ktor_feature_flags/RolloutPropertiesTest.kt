package io.github.trysac.ktor_feature_flags

import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.constraints.StringLength
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue

/** Property tests of the stable rollout hash and deterministic evaluation. */
class RolloutPropertiesTest {
    @Property
    fun bucketIsStableAndInRange(
        @ForAll
        @StringLength(max = MAX_INPUT)
        flagKey: String,
        @ForAll
        @StringLength(max = MAX_INPUT)
        userId: String,
    ) {
        val bucket = Evaluator.rolloutBucket(flagKey, userId)
        assertTrue(bucket in 0 until BUCKETS)
        assertEquals(bucket, Evaluator.rolloutBucket(flagKey, userId))
    }

    @Property
    fun evaluationIsDeterministic(
        @ForAll
        @StringLength(max = MAX_INPUT)
        flagKey: String,
        @ForAll
        @StringLength(max = MAX_INPUT)
        userId: String,
        @ForAll
        enabled: Boolean,
        @ForAll
        percent: Int,
    ) {
        val flag = Flag(flagKey.take(MAX_KEY), enabled, emptyList(), percent.mod(PERCENT_BUCKETS))
        val first = Evaluator.isEnabled(flag, EvaluationContext(userId))
        assertEquals(first, Evaluator.isEnabled(flag, EvaluationContext(userId)))
    }

    /** Shared literals of this test. */
    private companion object {
        const val BUCKETS = 100
        const val PERCENT_BUCKETS = 101
        const val MAX_KEY = 128
        const val MAX_INPUT = 128
    }
}
