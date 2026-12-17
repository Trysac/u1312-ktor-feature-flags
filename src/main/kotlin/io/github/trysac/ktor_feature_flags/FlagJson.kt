package io.github.trysac.ktor_feature_flags

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/** JSON (de)serialisation of flags, rules, audit entries and errors, without code generation. */
public object FlagJson {
    /** Rollout percentage used when the request does not supply one. */
    public const val DEFAULT_ROLLOUT_PERCENT: Int = 100

    /** Serialises [flag] to the REST wire format. */
    public fun flagToJson(flag: Flag): JsonObject =
        buildJsonObject {
            put("key", flag.key)
            put("enabled", flag.enabled)
            put("rolloutPercent", flag.rolloutPercent)
            put("rules", JsonArray(flag.rules.map(::ruleToJson)))
        }

    /** Serialises [rule] to the REST wire format. */
    public fun ruleToJson(rule: Rule): JsonObject =
        buildJsonObject {
            put("type", rule.type.name)
            put("attribute", rule.attribute)
            rule.value?.let { put("value", it) }
            put("values", JsonArray(rule.values.map(::JsonPrimitive)))
            put("segment", rule.segment)
        }

    /** Serialises [entry] to the REST wire format. */
    public fun auditToJson(entry: AuditEntry): JsonObject =
        buildJsonObject {
            put("timestampMillis", entry.timestampMillis)
            put("action", entry.action.name)
            put("flagKey", entry.flagKey)
            put("flag", flagToJson(entry.flag))
        }

    /** Serialises [error] to the REST error format with its machine-readable code. */
    public fun errorToJson(error: FlagServiceException): JsonObject =
        buildJsonObject {
            put("code", error.code)
            put("message", error.message ?: "")
        }

    /**
     * Parses a flag from the REST wire format; `rolloutPercent` and `rules` are optional.
     *
     * @throws InvalidFlagException when a required field is missing or has the wrong type
     */
    public fun flagFromJson(obj: JsonObject): Flag {
        val rules =
            (obj["rules"] as? JsonArray)?.map { element ->
                ruleFromJson(element as? JsonObject ?: throw InvalidFlagException("rule must be an object"))
            } ?: emptyList()
        return Flag(
            key = stringField(obj, "key"),
            enabled = booleanField(obj, "enabled"),
            rules = rules,
            rolloutPercent = optionalIntField(obj, "rolloutPercent", DEFAULT_ROLLOUT_PERCENT),
        )
    }

    /**
     * Parses a rule from the REST wire format; all fields except `type` are optional.
     *
     * @throws InvalidFlagException when `type` is missing or unknown, or a field has a wrong type
     */
    public fun ruleFromJson(obj: JsonObject): Rule {
        val typeName = stringField(obj, "type")
        val type =
            RuleType.entries.firstOrNull { it.name == typeName }
                ?: throw InvalidFlagException("unknown rule type: $typeName")
        return Rule(
            type = type,
            attribute = optionalStringField(obj, "attribute"),
            value = optionalStringField(obj, "value").ifEmpty { null },
            values =
                (obj["values"] as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                    ?: emptyList(),
            segment = optionalStringField(obj, "segment"),
        )
    }

    private fun stringField(
        obj: JsonObject,
        name: String,
    ): String {
        val primitive = obj[name] as? JsonPrimitive ?: throw InvalidFlagException("missing field: $name")
        if (!primitive.isString) {
            throw InvalidFlagException("field is not a string: $name")
        }
        return primitive.content
    }

    private fun optionalStringField(
        obj: JsonObject,
        name: String,
    ): String = (obj[name] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: ""

    private fun booleanField(
        obj: JsonObject,
        name: String,
    ): Boolean {
        val primitive = obj[name] as? JsonPrimitive ?: throw InvalidFlagException("missing field: $name")
        return primitive.booleanOrNull ?: throw InvalidFlagException("field is not a boolean: $name")
    }

    private fun optionalIntField(
        obj: JsonObject,
        name: String,
        default: Int,
    ): Int {
        val element = obj[name] ?: return default
        val primitive = element as? JsonPrimitive ?: throw InvalidFlagException("field is not an integer: $name")
        return primitive.intOrNull ?: throw InvalidFlagException("field is not an integer: $name")
    }
}
