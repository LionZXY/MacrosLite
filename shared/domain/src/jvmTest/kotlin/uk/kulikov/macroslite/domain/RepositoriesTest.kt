package uk.kulikov.macroslite.domain

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.domain.model.Food
import uk.kulikov.macroslite.domain.model.LogEntry
import uk.kulikov.macroslite.domain.model.Meal
import uk.kulikov.macroslite.domain.repo.DailyTargetRepository
import uk.kulikov.macroslite.domain.repo.FoodRepository
import uk.kulikov.macroslite.domain.repo.LogEntryRepository
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private class FixedClock(var t: Long = 100L) : NowMillis { override fun now(): Long = t }
private class StaticIds(prefix: String = "id") : IdGen {
    private var i = 0
    private val p = prefix
    override fun next(): String = "${p}-${++i}"
}

private fun freshDb(): MacrosDatabase {
    val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties())
    MacrosDatabase.Schema.create(driver)
    return MacrosDatabase(driver)
}

class RepositoriesTest {

    @Test fun food_create_observe_softDelete() = runTest {
        val db = freshDb(); val clock = FixedClock(); val ids = StaticIds("f")
        val repo = FoodRepository(db, clock, ids)

        val saved = repo.create(Food(
            id = "", source = "custom", offBarcode = null,
            name = "Oats", brand = null,
            per100gCalories = 379.0, per100gProteinG = 13.0,
            per100gFatG = 7.0, per100gCarbsG = 67.0,
            imageUrl = null, updatedAt = 0L, deleted = false,
        ))
        assertEquals("f-1", saved.id)
        assertEquals(100L, saved.updatedAt)

        clock.t = 200L
        repo.softDelete(saved.id)
        val byId = repo.byId(saved.id)
        assertNotNull(byId)
        assertEquals(true, byId.deleted)
        assertEquals(emptyList(), repo.search("Oats"))
    }

    @Test fun log_entry_lifecycle() = runTest {
        val db = freshDb(); val clock = FixedClock(); val ids = StaticIds("l")
        val foods = FoodRepository(db, clock, StaticIds("f"))
        val food = foods.create(Food("","custom",null,"X",null,0.0,0.0,0.0,0.0,null,0L,false))
        val repo = LogEntryRepository(db, clock, ids)
        val entry = repo.upsert(LogEntry("", LocalDate.parse("2026-05-25"), Meal.BREAKFAST, food.id, 140.0, 0L, false))
        assertEquals("l-1", entry.id)
        assertEquals(1, repo.byDateRange(entry.date, entry.date).size)
    }

    @Test fun daily_target_seed_and_upsert() = runTest {
        val db = freshDb(); val clock = FixedClock()
        val repo = DailyTargetRepository(db, clock)
        repo.seedIfMissing(DailyTarget.SCREENSHOT_DEFAULT)
        val t = repo.get()
        assertNotNull(t)
        assertEquals(2300, t.caloriesKcal)
        clock.t = 500L
        val updated = repo.upsert(t.copy(caloriesKcal = 2500))
        assertEquals(500L, updated.updatedAt)
    }

    @Test fun id_generator_returns_uuid_v4_shape() {
        val id = Uuid4Gen.next()
        // 8-4-4-4-12 hex
        assertEquals(36, id.length)
        assertEquals('4', id[14])      // version nibble
        assertNull(Regex("[^0-9a-f-]").find(id))
    }
}
