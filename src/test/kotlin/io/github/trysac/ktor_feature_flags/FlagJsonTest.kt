package io.github.trysac.ktor_feature_flags

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** Tests of the JSON wire format. */
class FlagJsonTest {
    @Test
    fun `flag and rule round trip`() {
        val flag =
            Flag(
                key = "checkout-v2",
                enabled = true,
                rules =
                    listOf(
                        Rule(RuleType.ATTRIBUTE_EQUALS, "plan", "pro"),
                        Rule(RuleType.IN_LIST, "tier", values = listOf("gold", "silver")),
                        Rule(RuleType.SEGMENT, segment = "beta"),
                    ),
                rolloutPercent = 50,
            )
        assertEquals(flag, FlagJson.flagFromJson(FlagJson.flagToJson(flag)))
        flag.rules.forEach { rule -> assertEquals(rule, FlagJson.ruleFromJson(FlagJson.ruleToJson(rule))) }
    }

    @Test
    fun `defaults round trip`() {
        val flag = Flag("dark-mode", true)
        assertEquals(flag, FlagJson.flagFromJson(FlagJson.flagToJson(flag)))
    }

    @Test
    fun `parse errors are typed`() {
        assertThrows<InvalidFlagException> {
            FlagJson.flagFromJson(buildJsonObject { put("enabled", true) })
        }
        assertThrows<InvalidFlagException> {
            FlagJson.flagFromJson(buildJsonObject { put("key", "a") })
        }
        assertThrows<InvalidFlagException> {
            FlagJson.flagFromJson(
                buildJsonObject {
                    put("key", "a")
                    put("enabled", "yes")
                },
            )
        }
        assertThrows<InvalidFlagException> {
            FlagJson.flagFromJson(
                buildJsonObject {
                    put("key", "a")
                    put("enabled", true)
                    put("rolloutPercent", "half")
                },
            )
        }
        assertThrows<InvalidFlagException> {
            FlagJson.flagFromJson(
                buildJsonObject {
                    put("key", "a")
                    put("enabled", true)
                    put("rules", JsonArray(listOf(JsonPrimitive(1))))
                },
            )
        }
        assertThrows<InvalidFlagException> { FlagJson.ruleFromJson(buildJsonObject { }) }
        assertThrows<InvalidFlagException> { FlagJson.ruleFromJson(buildJsonObject { put("type", "NOPE") }) }
        assertThrows<InvalidFlagException> { FlagJson.ruleFromJson(buildJsonObject { put("type", 1) }) }
    }

    @Test
    fun `audit and error json carry their codes and timestamps`() {
        val entry = AuditEntry(TIME, AuditAction.UPDATE, "a", Flag("a", false))
        val audit = FlagJson.auditToJson(entry)
        assertEquals("UPDATE", audit["action"]?.jsonPrimitive?.content)
        assertEquals("$TIME", audit["timestampMillis"]?.jsonPrimitive?.content)
        assertEquals("a", audit["flagKey"]?.jsonPrimitive?.content)
        val error = FlagJson.errorToJson(FlagNotFoundException("a"))
        assertEquals("flag_not_found", error["code"]?.jsonPrimitive?.content)
    }

    /** Shared literals of this test. */
    private companion object {
        const val TIME = 42L
    }
}
