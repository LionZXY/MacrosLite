package uk.kulikov.macroslite.domain.sync

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.test.runTest
import uk.kulikov.macroslite.api.*
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.IdGen
import uk.kulikov.macroslite.domain.NowMillis
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.domain.model.Food
import uk.kulikov.macroslite.domain.repo.DailyTargetRepository
import uk.kulikov.macroslite.domain.repo.FoodRepository
import uk.kulikov.macroslite.domain.repo.LogEntryRepository
import java.util.Properties
import kotlin.test.*

private class FakeClock(var t: Long = 100L) : NowMillis { override fun now() = t }
private class FakeIds(prefix: String) : IdGen { private var n = 0; private val p = prefix; override fun next() = "${p}-${++n}" }

private class FakeApi : MacrosSyncApi {
    var nextPull: SyncPullResponse = SyncPullResponse(emptyList(), emptyList(), null, serverNow = 0L)
    var lastPush: SyncPushRequest? = null
    var pushReturn: SyncPushResponse = SyncPushResponse(0L)
    var failPull = false
    var failPush = false
    override suspend fun pull(since: Long): SyncPullResponse {
        if (failPull) error("pull boom")
        return nextPull
    }
    override suspend fun push(req: SyncPushRequest): SyncPushResponse {
        if (failPush) error("push boom")
        lastPush = req
        return pushReturn
    }
}

private fun freshDb(): MacrosDatabase {
    val d = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties())
    MacrosDatabase.Schema.create(d)
    return MacrosDatabase(d)
}

class SyncOrchestratorTest {

    @Test fun first_sync_pushes_local_changes_then_pulls() = runTest {
        val db = freshDb(); val clock = FakeClock(); val api = FakeApi()
        val foods = FoodRepository(db, clock, FakeIds("f"))
        val logs = LogEntryRepository(db, clock, FakeIds("l"))
        val targets = DailyTargetRepository(db, clock)
        val sync = SyncOrchestrator(db, api, foods, logs, targets, clock)

        // Local change at t=100
        foods.create(Food("","custom",null,"Apple",null,52.0,0.3,0.2,14.0,null,0L,false))
        targets.upsert(DailyTarget.SCREENSHOT_DEFAULT)

        // Server has a different food at t=200
        api.nextPull = SyncPullResponse(
            foods = listOf(FoodDto("remote","off","1","Bread",null,250.0,8.0,3.0,49.0,null, updatedAt = 200L, deleted = false)),
            logEntries = emptyList(), dailyTarget = null, serverNow = 250L,
        )
        api.pushReturn = SyncPushResponse(serverNow = 250L)

        val result = sync.syncNow()
        assertTrue(result is SyncResult.Ok)
        assertNotNull(api.lastPush)
        assertEquals(1, api.lastPush!!.foods.size)
        assertEquals("Apple", api.lastPush!!.foods[0].name)
        assertNotNull(api.lastPush!!.dailyTarget)

        // After pull, the remote food is in local DB
        val remote = foods.byId("remote")
        assertNotNull(remote)
        assertEquals("Bread", remote.name)

        // Next push should see nothing new (last_pushed_at = 250L > 100L)
        val r2 = sync.syncNow()
        assertTrue(r2 is SyncResult.Ok)
        assertEquals(0, api.lastPush!!.foods.size)
    }

    @Test fun lww_local_wins_when_newer() = runTest {
        val db = freshDb(); val clock = FakeClock(t = 500L); val api = FakeApi()
        val foods = FoodRepository(db, clock, FakeIds("f"))
        val logs = LogEntryRepository(db, clock, FakeIds("l"))
        val targets = DailyTargetRepository(db, clock)
        val sync = SyncOrchestrator(db, api, foods, logs, targets, clock)

        foods.create(Food("","custom",null,"Mine",null,1.0,1.0,1.0,1.0,null,0L,false))
        val mine = foods.byId("f-1")!!  // updated_at = 500L

        api.nextPull = SyncPullResponse(
            foods = listOf(FoodDto(mine.id,"custom",null,"Stale",null,2.0,2.0,2.0,2.0,null, updatedAt = 100L, deleted = false)),
            logEntries = emptyList(), dailyTarget = null, serverNow = 600L,
        )
        sync.syncNow()
        assertEquals("Mine", foods.byId(mine.id)!!.name)
    }

    @Test fun lww_remote_wins_when_newer_including_tombstone() = runTest {
        val db = freshDb(); val clock = FakeClock(t = 100L); val api = FakeApi()
        val foods = FoodRepository(db, clock, FakeIds("f"))
        val logs = LogEntryRepository(db, clock, FakeIds("l"))
        val targets = DailyTargetRepository(db, clock)
        val sync = SyncOrchestrator(db, api, foods, logs, targets, clock)

        foods.create(Food("","custom",null,"Mine",null,1.0,1.0,1.0,1.0,null,0L,false))
        val mine = foods.byId("f-1")!!  // updated_at = 100L

        api.nextPull = SyncPullResponse(
            foods = listOf(FoodDto(mine.id,"custom",null,"Mine",null,1.0,1.0,1.0,1.0,null, updatedAt = 500L, deleted = true)),
            logEntries = emptyList(), dailyTarget = null, serverNow = 600L,
        )
        sync.syncNow()
        val after = foods.byId(mine.id)
        assertNotNull(after)
        assertTrue(after.deleted)
        assertEquals(500L, after.updatedAt)
    }

    @Test fun row_created_after_sync_with_stale_server_clock_still_propagates() = runTest {
        // Regression for cursor-clock-skew bug: if the server's clock is far ahead of the
        // client's, the old implementation advanced the push cursor to serverNow and any
        // subsequent local mutation (with a smaller local updated_at) was stranded forever.
        val db = freshDb(); val clock = FakeClock(t = 100L); val api = FakeApi()
        val foods = FoodRepository(db, clock, FakeIds("f"))
        val logs = LogEntryRepository(db, clock, FakeIds("l"))
        val targets = DailyTargetRepository(db, clock)
        val sync = SyncOrchestrator(db, api, foods, logs, targets, clock)

        foods.create(Food("","custom",null,"Apple",null,0.0,0.0,0.0,0.0,null,0L,false))
        // Server is hugely ahead of client.
        api.pushReturn = SyncPushResponse(serverNow = 10_000_000L)
        api.nextPull = SyncPullResponse(emptyList(), emptyList(), null, serverNow = 10_000_000L)
        sync.syncNow()

        // Client clock ticks forward a little; user adds a log entry.
        clock.t = 200L
        logs.upsert(uk.kulikov.macroslite.domain.model.LogEntry(
            id = "", date = kotlinx.datetime.LocalDate.parse("2026-05-25"),
            meal = uk.kulikov.macroslite.domain.model.Meal.BREAKFAST,
            foodId = "f-1", grams = 100.0, updatedAt = 0L, deleted = false,
        ))

        sync.syncNow()
        assertEquals(1, api.lastPush!!.logEntries.size)
        assertEquals(uk.kulikov.macroslite.domain.model.Meal.BREAKFAST.name, api.lastPush!!.logEntries[0].meal)
    }

    @Test fun push_error_reports_failure_and_does_not_advance_cursor() = runTest {
        val db = freshDb(); val clock = FakeClock(); val api = FakeApi()
        val foods = FoodRepository(db, clock, FakeIds("f"))
        val logs = LogEntryRepository(db, clock, FakeIds("l"))
        val targets = DailyTargetRepository(db, clock)
        val sync = SyncOrchestrator(db, api, foods, logs, targets, clock)

        foods.create(Food("","custom",null,"A",null,0.0,0.0,0.0,0.0,null,0L,false))
        api.failPush = true
        val r = sync.syncNow()
        assertTrue(r is SyncResult.Error)
        // Next time succeeds and pushes the same row again
        api.failPush = false
        sync.syncNow()
        assertEquals(1, api.lastPush!!.foods.size)
    }
}
