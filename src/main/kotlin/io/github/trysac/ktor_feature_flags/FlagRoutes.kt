package io.github.trysac.ktor_feature_flags

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Installs the feature-flag REST API on an [Application]: JSON content negotiation plus the
 * `/flags` and `/audit` routes backed by [store].
 */
public fun Application.flagService(store: FlagStore) {
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
    routing {
        flagRoutes(store)
    }
}

/** Mounts the feature-flag routes on an existing [Route] tree. */
public fun Route.flagRoutes(store: FlagStore) {
    route("/flags") {
        get {
            call.respond(store.list().map(FlagJson::flagToJson))
        }
        post {
            respondWithFlagWrite(call, HttpStatusCode.Created) {
                val flag = FlagJson.flagFromJson(call.receive<JsonObject>())
                FlagJson.flagToJson(store.create(flag))
            }
        }
        get("/{key}") {
            val key = call.parameters["key"].orEmpty()
            respondWithFlagWrite(call) {
                FlagJson.flagToJson(store.get(key))
            }
        }
        put("/{key}") {
            val key = call.parameters["key"].orEmpty()
            respondWithFlagWrite(call) {
                val flag = FlagJson.flagFromJson(call.receive<JsonObject>())
                FlagJson.flagToJson(store.update(key, flag))
            }
        }
    }
    get("/audit") {
        call.respond(store.audit().map(FlagJson::auditToJson))
    }
}

private suspend fun respondWithFlagWrite(
    call: ApplicationCall,
    status: HttpStatusCode = HttpStatusCode.OK,
    write: suspend () -> JsonObject,
) {
    try {
        call.respond(status, write())
    } catch (error: FlagServiceException) {
        call.respondFlagError(error)
    } catch (error: BadRequestException) {
        call.respond(
            HttpStatusCode.BadRequest,
            FlagJson.errorToJson(InvalidFlagException("malformed request body: ${error.message}")),
        )
    }
}

private suspend fun ApplicationCall.respondFlagError(error: FlagServiceException) {
    val status =
        when (error.code) {
            FlagNotFoundException.ERROR_CODE -> HttpStatusCode.NotFound
            InvalidFlagException.ERROR_CODE -> HttpStatusCode.BadRequest
            else -> HttpStatusCode.InsufficientStorage
        }
    respond(status, FlagJson.errorToJson(error))
}
