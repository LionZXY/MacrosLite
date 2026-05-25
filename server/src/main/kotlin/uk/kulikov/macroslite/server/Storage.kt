package uk.kulikov.macroslite.server

import uk.kulikov.macroslite.api.*
import uk.kulikov.macroslite.server.db.ServerDatabase

class Storage(private val db: ServerDatabase) {

    fun pull(userId: String, since: Long): SyncPullResponse {
        val q = db.serverQueries
        val foods = q.selectFoodsChangedSince(userId, since).executeAsList().map {
            FoodDto(it.id, it.source, it.off_barcode, it.name, it.brand,
                it.per_100g_calories, it.per_100g_protein_g, it.per_100g_fat_g, it.per_100g_carbs_g,
                it.image_url, it.updated_at, it.deleted == 1L)
        }
        val logs = q.selectLogEntriesChangedSince(userId, since).executeAsList().map {
            LogEntryDto(it.id, it.date, it.meal, it.food_id, it.grams, it.updated_at, it.deleted == 1L)
        }
        val targetRow = q.selectDailyTarget(userId).executeAsOneOrNull()
            ?.takeIf { it.updated_at > since }
        val target = targetRow?.let {
            DailyTargetDto(it.calories_kcal.toInt(), it.protein_g.toInt(), it.fat_g.toInt(), it.carbs_g.toInt(), it.updated_at)
        }
        return SyncPullResponse(foods, logs, target, serverNow = System.currentTimeMillis())
    }

    fun push(userId: String, req: SyncPushRequest): SyncPushResponse {
        val q = db.serverQueries
        for (f in req.foods) {
            val existing = q.selectFoodById(userId, f.id).executeAsOneOrNull()
            if (existing != null && existing.updated_at >= f.updatedAt) continue
            q.upsertFood(userId, f.id, f.source, f.offBarcode, f.name, f.brand,
                f.per100gCalories, f.per100gProteinG, f.per100gFatG, f.per100gCarbsG,
                f.imageUrl, f.updatedAt, if (f.deleted) 1L else 0L)
        }
        for (e in req.logEntries) {
            val existing = q.selectLogEntryById(userId, e.id).executeAsOneOrNull()
            if (existing != null && existing.updated_at >= e.updatedAt) continue
            q.upsertLogEntry(userId, e.id, e.date, e.meal, e.foodId, e.grams,
                e.updatedAt, if (e.deleted) 1L else 0L)
        }
        req.dailyTarget?.let { t ->
            val existing = q.selectDailyTarget(userId).executeAsOneOrNull()
            if (existing == null || t.updatedAt > existing.updated_at) {
                q.upsertDailyTarget(userId, t.caloriesKcal.toLong(), t.proteinG.toLong(),
                    t.fatG.toLong(), t.carbsG.toLong(), t.updatedAt)
            }
        }
        return SyncPushResponse(serverNow = System.currentTimeMillis())
    }

    fun gcOlderThan(cutoff: Long) {
        db.serverQueries.gcFoods(cutoff)
        db.serverQueries.gcLogEntries(cutoff)
    }
}
