package uk.kulikov.macroslite.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MacrosDatabaseTest {

    private fun freshDb(): MacrosDatabase = createDatabase(DbDriverFactory())

    @Test fun roundtrip_food() {
        val db = freshDb()
        db.macrosQueries.upsertFood(
            id = "f1", source = "custom", off_barcode = null,
            name = "Oats", brand = null,
            per_100g_calories = 379.0, per_100g_protein_g = 13.0,
            per_100g_fat_g = 7.0, per_100g_carbs_g = 67.0,
            image_url = null, updated_at = 100L, deleted = 0L,
        )
        val rows = db.macrosQueries.selectAllFoods().executeAsList()
        assertEquals(1, rows.size)
        assertEquals("Oats", rows[0].name)
    }

    @Test fun soft_delete_excluded_from_select_all() {
        val db = freshDb()
        db.macrosQueries.upsertFood(
            id = "f1", source = "custom", off_barcode = null,
            name = "X", brand = null,
            per_100g_calories = 0.0, per_100g_protein_g = 0.0,
            per_100g_fat_g = 0.0, per_100g_carbs_g = 0.0,
            image_url = null, updated_at = 1L, deleted = 0L,
        )
        db.macrosQueries.markFoodDeleted(updated_at = 2L, id = "f1")
        assertEquals(emptyList(), db.macrosQueries.selectAllFoods().executeAsList())
        assertNotNull(db.macrosQueries.selectFoodById("f1").executeAsOneOrNull())
    }

    @Test fun daily_target_singleton() {
        val db = freshDb()
        db.macrosQueries.upsertDailyTarget(2300, 115, 77, 288, 1L)
        db.macrosQueries.upsertDailyTarget(2400, 120, 80, 290, 2L)
        val t = db.macrosQueries.selectDailyTarget().executeAsOne()
        assertEquals(2400, t.calories_kcal)
        assertEquals(2L, t.updated_at)
    }

    @Test fun log_entry_changed_since() {
        val db = freshDb()
        db.macrosQueries.upsertFood(
            "f1","custom",null,"X",null,0.0,0.0,0.0,0.0,null, updated_at = 1L, deleted = 0L
        )
        db.macrosQueries.upsertLogEntry("l1", "2026-05-25", "BREAKFAST", "f1", 100.0, 5L, 0L)
        db.macrosQueries.upsertLogEntry("l2", "2026-05-25", "LUNCH",     "f1", 50.0,  3L, 0L)
        val changed = db.macrosQueries.selectLogEntriesChangedSince(4L).executeAsList()
        assertEquals(1, changed.size)
        assertEquals("l1", changed[0].id)
    }

    @Test fun gc_tombstones() {
        val db = freshDb()
        db.macrosQueries.upsertFood("f1","custom",null,"X",null,0.0,0.0,0.0,0.0,null,1L,1L)
        db.macrosQueries.gcFoods(updated_at = 2L)
        assertNull(db.macrosQueries.selectFoodById("f1").executeAsOneOrNull())
    }
}
