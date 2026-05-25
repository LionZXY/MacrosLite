package uk.kulikov.macroslite.network

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.test.runTest
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.NowMillis
import java.util.Properties
import kotlin.test.*

private class TickClock(start: Long = 1_000_000L, val step: Long = 1) : NowMillis {
    var t = start
    override fun now(): Long { val v = t; t += step; return v }
}

class OffCacheRepositoryTest {

    private fun freshDb(): MacrosDatabase {
        val d = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties())
        MacrosDatabase.Schema.create(d)
        return MacrosDatabase(d)
    }

    @Test fun second_lookup_hits_cache() = runTest {
        val db = freshDb()
        var hits = 0
        val engine = MockEngine { _ ->
            hits++
            respond(
                ByteReadChannel("""{"status":1,"code":"1","product":{"code":"1","product_name":"X"}}"""),
                HttpStatusCode.OK,
                headersOf("Content-Type", "application/json"),
            )
        }
        val client = OffApiClient(OffCredentials("u", "p"), engine = engine)
        val repo = OffCacheRepository(db, client, TickClock())
        repo.lookupBarcode("1"); repo.lookupBarcode("1"); repo.lookupBarcode("1")
        assertEquals(1, hits)
    }
}
