package uk.kulikov.macroslite.server

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.client.plugins.auth.*
import io.ktor.client.plugins.auth.providers.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import uk.kulikov.macroslite.server.db.ServerDatabase

class AuthTest {

    private fun freshDb(): ServerDatabase {
        val d = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties())
        ServerDatabase.Schema.create(d)
        return ServerDatabase(d)
    }

    @Test fun healthz_is_open() = testApplication {
        val db = freshDb()
        application { configure(db) }
        val resp = client.get("/healthz")
        assertEquals(HttpStatusCode.OK, resp.status)
        assertEquals("ok", resp.bodyAsText())
    }

    @Test fun auth_check_rejects_anonymous() = testApplication {
        val db = freshDb()
        application { configure(db) }
        val resp = client.post("/api/auth/check")
        assertEquals(HttpStatusCode.Unauthorized, resp.status)
    }

    @Test fun auth_check_accepts_valid_creds() = testApplication {
        val db = freshDb()
        db.serverQueries.upsertUser("n", Passwords.hash("secret"))
        application { configure(db) }
        val authedClient = createClient {
            install(Auth) {
                basic { credentials { BasicAuthCredentials("n", "secret") }; sendWithoutRequest { true } }
            }
        }
        val resp = authedClient.post("/api/auth/check")
        assertEquals(HttpStatusCode.OK, resp.status)
        assertEquals("ok for n", resp.bodyAsText())
    }

    @Test fun password_hash_roundtrip() {
        val h = Passwords.hash("hunter2")
        kotlin.test.assertTrue(Passwords.verify("hunter2", h))
        kotlin.test.assertFalse(Passwords.verify("wrong", h))
    }
}
