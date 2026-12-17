package io.github.trysac.ktor_feature_flags

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * Client SDK: fetches the flags once, caches them and evaluates locally without further
 * requests. The caller owns the [client] (install ContentNegotiation with kotlinx JSON on it) and
 * its lifecycle.
 */
public class FlagClient(
    private val client: HttpClient,
    private val baseUrl: String = "",
) {
    /** Cached flags by key; empty until the first [refresh]. */
    private var cache: Map<String, Flag> = emptyMap()

    /** Fetches every flag from `GET /flags` and replaces the local cache. */
    public suspend fun refresh() {
        val flags = client.get("$baseUrl/flags").body<JsonArray>()
        cache =
            flags
                .mapNotNull { it as? JsonObject }
                .map(FlagJson::flagFromJson)
                .associateBy(Flag::key)
    }

    /** Snapshot of the cached flags. */
    public fun cachedFlags(): List<Flag> = cache.values.toList()

    /**
     * Evaluates a cached flag locally; unknown flags are off. Performs no I/O, so the answer is
     * stable until the next [refresh].
     */
    public fun isEnabled(
        key: String,
        context: EvaluationContext,
    ): Boolean = cache[key]?.let { Evaluator.isEnabled(it, context) } ?: false
}
