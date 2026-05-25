package uk.kulikov.macroslite.server

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.calllogging.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.http.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import uk.kulikov.macroslite.api.ApiRoutes
import uk.kulikov.macroslite.server.db.ServerDatabase
import java.util.Properties

fun buildDatabase(path: String): ServerDatabase {
    val driver = JdbcSqliteDriver("jdbc:sqlite:$path", Properties())
    // Create schema if missing
    try { ServerDatabase.Schema.create(driver) } catch (_: Throwable) {}
    return ServerDatabase(driver)
}

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    val dbPath = System.getenv("MACROS_DB_PATH") ?: "macros.db"
    val db = buildDatabase(dbPath)
    bootstrapAdmin(db)

    embeddedServer(Netty, port = port, host = "0.0.0.0") {
        configure(db)
    }.start(wait = true)
}

fun Application.configure(db: ServerDatabase) {
    install(CallLogging)
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true; explicitNulls = false })
    }
    install(StatusPages) {
        exception<Throwable> { call, cause ->
            call.respondText(text = cause.message ?: "Internal error", status = HttpStatusCode.InternalServerError)
        }
    }
    installAuth(db)
    val storage = Storage(db)
    routing {
        get(ApiRoutes.HEALTHZ) { call.respondText("ok") }
        authenticate("auth-basic") {
            post(ApiRoutes.AUTH_CHECK) {
                val u = call.principal<UserPrincipal>()!!
                call.respondText("ok for ${u.userId}")
            }
            syncRoutes(storage)
        }
    }
    // GC tombstones at startup, then every 24h. Skipped under tests via env flag.
    if (System.getenv("MACROS_DISABLE_GC") != "1") {
        val gcScope = CoroutineScope(Dispatchers.Default)
        gcScope.launch {
            while (true) {
                storage.gcOlderThan(System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000)
                delay(24L * 60 * 60 * 1000)
            }
        }
    }
}
