package uk.kulikov.macroslite.server

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import uk.kulikov.macroslite.api.ApiRoutes
import uk.kulikov.macroslite.api.SyncPushRequest

fun Route.syncRoutes(storage: Storage) {
    get(ApiRoutes.SYNC) {
        val user = call.principal<UserPrincipal>()!!
        val since = call.request.queryParameters[ApiRoutes.SINCE_PARAM]?.toLongOrNull() ?: 0L
        call.respond(storage.pull(user.userId, since))
    }
    post(ApiRoutes.SYNC) {
        val user = call.principal<UserPrincipal>()!!
        val body = call.receive<SyncPushRequest>()
        call.respond(HttpStatusCode.OK, storage.push(user.userId, body))
    }
}
