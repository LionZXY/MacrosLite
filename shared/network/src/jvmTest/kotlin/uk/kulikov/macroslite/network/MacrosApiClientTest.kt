package uk.kulikov.macroslite.network

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.client.engine.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlinx.coroutines.test.runTest
import uk.kulikov.macroslite.api.FoodDto
import uk.kulikov.macroslite.api.SyncPushRequest
import uk.kulikov.macroslite.server.Passwords
import uk.kulikov.macroslite.server.configure
import uk.kulikov.macroslite.server.db.ServerDatabase
import java.net.ServerSocket
import java.util.Properties
import kotlin.test.*

private fun freePort(): Int = ServerSocket(0).use { it.localPort }

class MacrosApiClientTest {

    @Test fun push_and_pull_via_embedded_server() = runTest {
        val port = freePort()
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties())
        ServerDatabase.Schema.create(driver)
        val db = ServerDatabase(driver).also { it.serverQueries.upsertUser("n", Passwords.hash("s")) }

        val server = embeddedServer(Netty, port = port) { configure(db) }.start(wait = false)
        try {
            val client = MacrosApiClient(ServerCredentials("http://127.0.0.1:$port", "n", "s"))
            assertTrue(client.authCheck())
            val pushResp = client.push(SyncPushRequest(
                foods = listOf(FoodDto("f1", "custom", null, "Test", null, 1.0, 1.0, 1.0, 1.0, null, 100L, false)),
                logEntries = emptyList(), dailyTarget = null,
            ))
            assertTrue(pushResp.serverNow > 0)
            val pull = client.pull(0)
            assertEquals(1, pull.foods.size)
            assertEquals("Test", pull.foods[0].name)
            client.close()
        } finally {
            server.stop(100, 500)
        }
    }
}
