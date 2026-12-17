package io.github.trysac.ktor_feature_flags

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** Tests of the in-memory store, its validation limits and its audit log. */
class FlagStoreTest {
    @Test
    fun `create, read, list and audit`() {
        val store = FlagStore(clock = { TIME })
        val flag = Flag("checkout-v2", true, listOf(Rule(RuleType.ATTRIBUTE_EQUALS, "plan", "pro")))
        assertEquals(flag, store.create(flag))
        assertEquals(flag, store.get("checkout-v2"))
        assertEquals(listOf(flag), store.list())
        val audit = store.audit()
        assertEquals(1, audit.size)
        assertEquals(AuditAction.CREATE, audit[0].action)
        assertEquals(TIME, audit[0].timestampMillis)
        assertEquals("checkout-v2", audit[0].flagKey)
    }

    @Test
    fun `update writes an audit entry`() {
        val store = FlagStore(clock = { UPDATE_TIME })
        store.create(Flag("dark-mode", true))
        store.update("dark-mode", Flag("dark-mode", false))
        assertEquals(false, store.get("dark-mode").enabled)
        val audit = store.audit()
        assertEquals(2, audit.size)
        assertEquals(AuditAction.UPDATE, audit[1].action)
        assertEquals("dark-mode", audit[1].flagKey)
    }

    @Test
    fun `unknown flag throws FlagNotFoundException`() {
        val store = FlagStore()
        val error = assertThrows<FlagNotFoundException> { store.get("nope") }
        assertEquals("flag_not_found", error.code)
    }

    @Test
    fun `duplicate create and key change are rejected`() {
        val store = FlagStore()
        store.create(Flag("a", true))
        val duplicate = assertThrows<InvalidFlagException> { store.create(Flag("a", true)) }
        assertEquals("invalid_flag", duplicate.code)
        val changed = assertThrows<InvalidFlagException> { store.update("a", Flag("b", true)) }
        assertEquals("invalid_flag", changed.code)
        assertThrows<FlagNotFoundException> { store.update("missing", Flag("missing", true)) }
    }

    @Test
    fun `validation rejects invalid flags`() {
        val store = FlagStore()
        assertThrows<InvalidFlagException> { store.create(Flag("", true)) }
        assertThrows<InvalidFlagException> { store.create(Flag("bad key!", true)) }
        assertThrows<InvalidFlagException> { store.create(Flag("a", true, rolloutPercent = 101)) }
        assertThrows<InvalidFlagException> { store.create(Flag("a", true, rolloutPercent = -1)) }
        assertThrows<InvalidFlagException> {
            store.create(Flag("a", true, List(TOO_MANY_RULES) { Rule(RuleType.SEGMENT, segment = "s") }))
        }
        assertThrows<InvalidFlagException> {
            store.create(Flag("a", true, listOf(Rule(RuleType.ATTRIBUTE_EQUALS, "plan"))))
        }
        assertThrows<InvalidFlagException> {
            store.create(Flag("a", true, listOf(Rule(RuleType.ATTRIBUTE_EQUALS, "bad attr", "pro"))))
        }
        assertThrows<InvalidFlagException> {
            store.create(Flag("a", true, listOf(Rule(RuleType.IN_LIST, "tier"))))
        }
        assertThrows<InvalidFlagException> {
            store.create(
                Flag("a", true, listOf(Rule(RuleType.IN_LIST, "tier", values = List(TOO_MANY_VALUES) { "v" }))),
            )
        }
        assertThrows<InvalidFlagException> {
            store.create(Flag("a", true, listOf(Rule(RuleType.SEGMENT, segment = "bad segment"))))
        }
        assertThrows<InvalidFlagException> {
            store.create(Flag("a", true, listOf(Rule(RuleType.ATTRIBUTE_EQUALS, "plan", "v".repeat(LONG_VALUE)))))
        }
    }

    @Test
    fun `store cap rejects new flags`() {
        val store = FlagStore(maxFlags = 1)
        store.create(Flag("a", true))
        val error = assertThrows<StoreLimitException> { store.create(Flag("b", true)) }
        assertEquals("store_limit", error.code)
    }

    @Test
    fun `audit log evicts oldest entries at its cap`() {
        val store = FlagStore(maxAuditEntries = 2, clock = { TIME })
        store.create(Flag("a", true))
        store.create(Flag("b", true))
        store.create(Flag("c", true))
        val audit = store.audit()
        assertEquals(2, audit.size)
        assertEquals(listOf("b", "c"), audit.map { it.flagKey })
    }

    @Test
    fun `constructor rejects invalid caps`() {
        assertThrows<IllegalArgumentException> { FlagStore(maxFlags = 0) }
        assertThrows<IllegalArgumentException> { FlagStore(maxAuditEntries = -1) }
    }

    /** Shared literals of this test. */
    private companion object {
        const val TIME = 42L
        const val UPDATE_TIME = 7L
        const val TOO_MANY_RULES = 21
        const val TOO_MANY_VALUES = 101
        const val LONG_VALUE = 300
    }
}
