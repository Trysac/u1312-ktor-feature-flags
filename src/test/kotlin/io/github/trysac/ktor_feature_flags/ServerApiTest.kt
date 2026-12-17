package io.github.trysac.ktor_feature_flags

import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** REST API tests against the Ktor test host. */
class ServerApiTest {
    @Test
    fun `create, read, update and audit flags over REST`() =
        testApplication {
            val store = FlagStore(clock = { FIXED_TIME })
            application { flagService(store) }
            val client = createClient { install(ContentNegotiation) { json() } }

            val created = client.post("/flags") { setBody(TextContent(CREATE_BODY, ContentType.Application.Json)) }
            assertEquals(HttpStatusCode.Created, created.status)
            assertEquals("checkout-v2", created.body<JsonObject>()["key"]?.jsonPrimitive?.content)

            val read = client.get("/flags/checkout-v2")
            assertEquals(HttpStatusCode.OK, read.status)
            assertEquals("true", read.body<JsonObject>()["enabled"]?.jsonPrimitive?.content)

            val updated =
                client.put("/flags/checkout-v2") {
                    setBody(TextContent(UPDATE_BODY, ContentType.Application.Json))
                }
            assertEquals(HttpStatusCode.OK, updated.status)
            assertEquals("false", updated.body<JsonObject>()["enabled"]?.jsonPrimitive?.content)

            assertEquals(1, client.get("/flags").body<JsonArray>().size)

            val audit = client.get("/audit").body<JsonArray>()
            assertEquals(2, audit.size)
            assertEquals("CREATE", audit[0].jsonObject["action"]?.jsonPrimitive?.content)
            assertEquals("UPDATE", audit[1].jsonObject["action"]?.jsonPrimitive?.content)
            assertEquals("$FIXED_TIME", audit[0].jsonObject["timestampMillis"]?.jsonPrimitive?.content)
        }

    @Test
    fun `unknown flag returns 404 with a machine-readable code`() =
        testApplication {
            val store = FlagStore()
            application { flagService(store) }
            val client = createClient { install(ContentNegotiation) { json() } }
            val response = client.get("/flags/nope")
            assertEquals(HttpStatusCode.NotFound, response.status)
            assertEquals("flag_not_found", response.body<JsonObject>()["code"]?.jsonPrimitive?.content)
        }

    @Test
    fun `duplicate create and malformed bodies return 400`() =
        testApplication {
            val store = FlagStore()
            store.create(Flag("checkout-v2", true))
            application { flagService(store) }
            val client = createClient { install(ContentNegotiation) { json() } }

            val duplicate = client.post("/flags") { setBody(TextContent(CREATE_BODY, ContentType.Application.Json)) }
            assertEquals(HttpStatusCode.BadRequest, duplicate.status)
            assertEquals("invalid_flag", duplicate.body<JsonObject>()["code"]?.jsonPrimitive?.content)

            val wrongType =
                client.post(
                    "/flags",
                ) { setBody(TextContent("{\"key\": 42, \"enabled\": true}", ContentType.Application.Json)) }
            assertEquals(HttpStatusCode.BadRequest, wrongType.status)

            val notJson =
                client.post("/flags") { setBody(TextContent("not json at all", ContentType.Application.Json)) }
            assertEquals(HttpStatusCode.BadRequest, notJson.status)
        }

    /** Shared literals of this test. */
    private companion object {
        const val FIXED_TIME = 1234L
        const val CREATE_BODY =
            "{\"key\":\"checkout-v2\",\"enabled\":true,\"rolloutPercent\":100," +
                "\"rules\":[{\"type\":\"SEGMENT\",\"attribute\":\"\",\"values\":[],\"segment\":\"beta\"}]}"
        const val UPDATE_BODY =
            "{\"key\":\"checkout-v2\",\"enabled\":false,\"rolloutPercent\":100,\"rules\":[]}"
    }
}
