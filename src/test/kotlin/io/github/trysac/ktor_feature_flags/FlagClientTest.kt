package io.github.trysac.ktor_feature_flags

import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Client SDK tests against the Ktor test host. */
class FlagClientTest {
    @Test
    fun `client caches flags and evaluates locally`() =
        testApplication {
            val store = FlagStore()
            store.create(
                Flag("checkout-v2", true, listOf(Rule(RuleType.SEGMENT, segment = "beta")), rolloutPercent = 0),
            )
            store.create(Flag("dark-mode", true, rolloutPercent = 50))
            application { flagService(store) }
            val client = createClient { install(ContentNegotiation) { json() } }
            val sdk = FlagClient(client)

            assertEquals(0, sdk.cachedFlags().size)
            sdk.refresh()
            assertEquals(2, sdk.cachedFlags().size)

            assertTrue(sdk.isEnabled("checkout-v2", EvaluationContext("user-42", segments = setOf("beta"))))
            assertFalse(sdk.isEnabled("checkout-v2", EvaluationContext("user-42", segments = setOf("alpha"))))

            val enabled = (0 until USERS).count { sdk.isEnabled("dark-mode", EvaluationContext("user-$it")) }
            assertTrue(enabled in MIN_ENABLED..MAX_ENABLED, "enabled=$enabled")
            assertFalse(sdk.isEnabled("unknown-flag", EvaluationContext("user-42")))

            store.update("dark-mode", Flag("dark-mode", false))
            sdk.refresh()
            assertFalse(sdk.isEnabled("dark-mode", EvaluationContext("user-0")))
        }

    /** Shared literals of this test. */
    private companion object {
        const val USERS = 1_000
        const val MIN_ENABLED = 400
        const val MAX_ENABLED = 600
    }
}
