package uk.kulikov.macroslite.server

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.client.call.*
import io.ktor.client.plugins.auth.*
import io.ktor.client.plugins.auth.providers.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.*
import kotlinx.serialization.json.Json
import uk.kulikov.macroslite.api.*
import uk.kulikov.macroslite.server.db.ServerDatabase
import java.util.Properties
import kotlin.test.*

class SyncRoutesTest {

    private fun freshDb(): ServerDatabase {
        val d = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties())
        ServerDatabase.Schema.create(d)
        return ServerDatabase(d).also { it.serverQueries.upsertUser("n", Passwords.hash("s")) }
    }

    private fun ApplicationTestBuilder.authed() = createClient {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; explicitNulls = false }) }
        install(Auth) { basic { credentials { BasicAuthCredentials("n","s") }; sendWithoutRequest { true } } }
    }

    @Test fun pull_returns_empty_initially() = testApplication {
        val db = freshDb(); application { configure(db) }
        val resp: SyncPullResponse = authed().get("/api/sync?since=0").body()
        assertEquals(emptyList(), resp.foods)
        assertEquals(emptyList(), resp.logEntries)
        assertNull(resp.dailyTarget)
        assertTrue(resp.serverNow > 0)
    }

    @Test fun push_then_pull_roundtrip() = testApplication {
        val db = freshDb(); application { configure(db) }
        val client = authed()
        val push = SyncPushRequest(
            foods = listOf(FoodDto("f1","custom",null,"Oats",null,379.0,13.0,7.0,67.0,null,100L,false)),
            logEntries = listOf(LogEntryDto("l1","2026-05-25","BREAKFAST","f1",140.0,100L,false)),
            dailyTarget = DailyTargetDto(2300,115,77,288,100L),
        )
        val pushResp: SyncPushResponse = client.post("/api/sync") {
            contentType(ContentType.Application.Json); setBody(push)
        }.body()
        assertTrue(pushResp.serverNow > 0)

        val pull: SyncPullResponse = client.get("/api/sync?since=0").body()
        assertEquals(1, pull.foods.size); assertEquals("Oats", pull.foods[0].name)
        assertEquals(1, pull.logEntries.size); assertEquals("l1", pull.logEntries[0].id)
        assertNotNull(pull.dailyTarget); assertEquals(2300, pull.dailyTarget!!.caloriesKcal)
    }

    @Test fun lww_server_takes_newer_row() = testApplication {
        val db = freshDb(); application { configure(db) }
        val client = authed()
        client.post("/api/sync") {
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(
                foods = listOf(FoodDto("f1","custom",null,"v1",null,1.0,1.0,1.0,1.0,null,100L,false)),
                logEntries = emptyList(), dailyTarget = null,
            ))
        }
        // Stale push (lower updated_at) is ignored
        client.post("/api/sync") {
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(
                foods = listOf(FoodDto("f1","custom",null,"stale",null,1.0,1.0,1.0,1.0,null,50L,false)),
                logEntries = emptyList(), dailyTarget = null,
            ))
        }
        val pull: SyncPullResponse = client.get("/api/sync?since=0").body()
        assertEquals(1, pull.foods.size)
        assertEquals("v1", pull.foods[0].name)
    }

    @Test fun since_filter_returns_only_newer() = testApplication {
        val db = freshDb(); application { configure(db) }
        val client = authed()
        client.post("/api/sync") {
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(
                foods = listOf(
                    FoodDto("a","custom",null,"A",null,0.0,0.0,0.0,0.0,null,100L,false),
                    FoodDto("b","custom",null,"B",null,0.0,0.0,0.0,0.0,null,200L,false),
                ),
                logEntries = emptyList(), dailyTarget = null,
            ))
        }
        val pull: SyncPullResponse = client.get("/api/sync?since=150").body()
        assertEquals(1, pull.foods.size)
        assertEquals("b", pull.foods[0].id)
    }

    @Test fun per_user_scoping() = testApplication {
        val db = freshDb()
        db.serverQueries.upsertUser("other", Passwords.hash("o"))
        application { configure(db) }
        val n = authed()
        n.post("/api/sync") {
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(
                foods = listOf(FoodDto("x","custom",null,"mine",null,0.0,0.0,0.0,0.0,null,100L,false)),
                logEntries = emptyList(), dailyTarget = null,
            ))
        }
        val other = createClient {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; explicitNulls = false }) }
            install(Auth) { basic { credentials { BasicAuthCredentials("other","o") }; sendWithoutRequest { true } } }
        }
        val pull: SyncPullResponse = other.get("/api/sync?since=0").body()
        assertEquals(emptyList(), pull.foods)
    }
}
