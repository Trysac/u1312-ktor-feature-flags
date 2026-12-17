package io.github.trysac.ktor_feature_flags

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** Tests of rule matching and the stable percentage rollout. */
class EvaluatorTest {
    private val context =
        EvaluationContext("user-42", mapOf("plan" to "pro", "tier" to "gold"), setOf("beta"))

    @Test
    fun `attribute equals rule matches only the expected value`() {
        val rule = Rule(RuleType.ATTRIBUTE_EQUALS, "plan", "pro")
        assertTrue(Evaluator.ruleMatches(rule, context))
        assertFalse(Evaluator.ruleMatches(rule, context.copy(attributes = mapOf("plan" to "free"))))
        assertFalse(Evaluator.ruleMatches(rule, context.copy(attributes = emptyMap())))
    }

    @Test
    fun `in-list rule matches any listed value`() {
        val rule = Rule(RuleType.IN_LIST, "tier", values = listOf("gold", "silver"))
        assertTrue(Evaluator.ruleMatches(rule, context))
        assertFalse(Evaluator.ruleMatches(rule, context.copy(attributes = mapOf("tier" to "bronze"))))
        assertFalse(Evaluator.ruleMatches(rule, context.copy(attributes = emptyMap())))
    }

    @Test
    fun `segment rule matches a segment the user belongs to`() {
        val rule = Rule(RuleType.SEGMENT, segment = "beta")
        assertTrue(Evaluator.ruleMatches(rule, context))
        assertFalse(Evaluator.ruleMatches(rule, context.copy(segments = setOf("alpha"))))
    }

    @Test
    fun `disabled flag never enables`() {
        val flag = Flag("checkout-v2", false, listOf(Rule(RuleType.SEGMENT, segment = "beta")))
        assertFalse(Evaluator.isEnabled(flag, context))
    }

    @Test
    fun `matching rule overrides percentage rollout`() {
        val flag =
            Flag("checkout-v2", true, listOf(Rule(RuleType.SEGMENT, segment = "beta")), rolloutPercent = 0)
        assertTrue(Evaluator.isEnabled(flag, context))
    }

    @Test
    fun `rollout bucket is stable and within range`() {
        val bucket = Evaluator.rolloutBucket("checkout-v2", "user-42")
        assertTrue(bucket in 0 until BUCKETS)
        assertEquals(bucket, Evaluator.rolloutBucket("checkout-v2", "user-42"))
    }

    @Test
    fun `oversized rollout inputs are rejected`() {
        val long = "x".repeat(MAX_HASH_INPUT + 1)
        val error = assertThrows<InvalidFlagException> { Evaluator.rolloutBucket(long, "user-42") }
        assertEquals("invalid_flag", error.code)
        assertThrows<InvalidFlagException> { Evaluator.rolloutBucket("checkout-v2", long) }
    }

    @Test
    fun `percentage rollout covers everyone at 100 and nobody at 0`() {
        val all = Flag("checkout-v2", true, rolloutPercent = 100)
        val none = Flag("checkout-v2", true, rolloutPercent = 0)
        for (user in 0 until BUCKETS) {
            assertTrue(Evaluator.isEnabled(all, EvaluationContext("user-$user")))
            assertFalse(Evaluator.isEnabled(none, EvaluationContext("user-$user")))
        }
    }

    @Test
    fun `percentage rollout is near target over many users`() {
        val half = Flag("checkout-v2", true, rolloutPercent = 50)
        val tenth = Flag("checkout-v2", true, rolloutPercent = 10)
        val halfEnabled = (0 until USERS).count { Evaluator.isEnabled(half, EvaluationContext("user-$it")) }
        val tenthEnabled = (0 until USERS).count { Evaluator.isEnabled(tenth, EvaluationContext("user-$it")) }
        assertTrue(halfEnabled in HALF_MIN..HALF_MAX, "halfEnabled=$halfEnabled")
        assertTrue(tenthEnabled in TENTH_MIN..TENTH_MAX, "tenthEnabled=$tenthEnabled")
    }

    /** Shared literals of this test. */
    private companion object {
        const val BUCKETS = 100
        const val USERS = 10_000
        const val HALF_MIN = 4_500
        const val HALF_MAX = 5_500
        const val TENTH_MIN = 900
        const val TENTH_MAX = 1_100
        const val MAX_HASH_INPUT = 1024
    }
}
