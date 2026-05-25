package uk.kulikov.macroslite.domain.sync

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uk.kulikov.macroslite.api.SyncPushRequest
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.NowMillis
import uk.kulikov.macroslite.domain.repo.DailyTargetRepository
import uk.kulikov.macroslite.domain.repo.FoodRepository
import uk.kulikov.macroslite.domain.repo.LogEntryRepository
import uk.kulikov.macroslite.domain.toDomain
import uk.kulikov.macroslite.domain.toDto

private const val T_FOOD = "food"
private const val T_LOG  = "log_entry"
private const val T_TGT  = "daily_target"

class SyncOrchestrator(
    private val db: MacrosDatabase,
    private val api: MacrosSyncApi,
    private val foods: FoodRepository,
    private val logs: LogEntryRepository,
    private val targets: DailyTargetRepository,
    private val now: NowMillis,
) {
    private val mutex = Mutex()

    suspend fun syncNow(): SyncResult = mutex.withLock {
        try {
            val q = db.macrosQueries

            // ---- PUSH ----
            val lastPushed = listOf(T_FOOD, T_LOG, T_TGT).associateWith {
                q.selectSyncState(it).executeAsOneOrNull()?.last_pushed_at ?: 0L
            }
            val pushFoods = q.selectFoodsChangedSince(lastPushed[T_FOOD]!!).executeAsList()
                .map { it.toDomain().toDto() }
            val pushLogs  = q.selectLogEntriesChangedSince(lastPushed[T_LOG]!!).executeAsList()
                .map { it.toDomain().toDto() }
            val curTarget = q.selectDailyTarget().executeAsOneOrNull()
            val pushTarget = curTarget
                ?.takeIf { it.updated_at > lastPushed[T_TGT]!! }
                ?.toDomain()?.toDto()

            val pushResp = api.push(SyncPushRequest(pushFoods, pushLogs, pushTarget))
            // advance pushed cursor only after successful push
            val pushedCursor = pushResp.serverNow
            listOf(T_FOOD, T_LOG, T_TGT).forEach { table ->
                val prev = q.selectSyncState(table).executeAsOneOrNull()
                q.upsertSyncState(table, prev?.last_pulled_at ?: 0L, pushedCursor)
            }

            // ---- PULL ----
            val pullCursor = q.selectSyncState(T_FOOD).executeAsOneOrNull()?.last_pulled_at ?: 0L
            val pull = api.pull(pullCursor)
            var pulledRows = 0

            for (f in pull.foods) {
                val existing = q.selectFoodById(f.id).executeAsOneOrNull()
                if (existing == null || f.updatedAt > existing.updated_at) {
                    q.upsertFood(
                        id = f.id, source = f.source, off_barcode = f.offBarcode,
                        name = f.name, brand = f.brand,
                        per_100g_calories = f.per100gCalories, per_100g_protein_g = f.per100gProteinG,
                        per_100g_fat_g = f.per100gFatG, per_100g_carbs_g = f.per100gCarbsG,
                        image_url = f.imageUrl, updated_at = f.updatedAt,
                        deleted = if (f.deleted) 1L else 0L,
                    )
                    pulledRows++
                }
            }
            for (e in pull.logEntries) {
                val existing = q.selectLogEntriesChangedSince(-1).executeAsList().firstOrNull { it.id == e.id }
                if (existing == null || e.updatedAt > existing.updated_at) {
                    q.upsertLogEntry(
                        id = e.id, date = e.date, meal = e.meal, food_id = e.foodId,
                        grams = e.grams, updated_at = e.updatedAt,
                        deleted = if (e.deleted) 1L else 0L,
                    )
                    pulledRows++
                }
            }
            pull.dailyTarget?.let { t ->
                val existing = q.selectDailyTarget().executeAsOneOrNull()
                if (existing == null || t.updatedAt > existing.updated_at) {
                    q.upsertDailyTarget(
                        calories_kcal = t.caloriesKcal.toLong(),
                        protein_g = t.proteinG.toLong(),
                        fat_g = t.fatG.toLong(),
                        carbs_g = t.carbsG.toLong(),
                        updated_at = t.updatedAt,
                    )
                    pulledRows++
                }
            }

            // advance pulled cursor
            listOf(T_FOOD, T_LOG, T_TGT).forEach { table ->
                val prev = q.selectSyncState(table).executeAsOneOrNull()
                q.upsertSyncState(table, pull.serverNow, prev?.last_pushed_at ?: pushedCursor)
            }

            // GC tombstones older than 30 days
            val gcCutoff = now.now() - 30L * 24 * 60 * 60 * 1000
            q.gcFoods(gcCutoff)
            q.gcLogEntries(gcCutoff)

            SyncResult.Ok(
                pulledRows = pulledRows,
                pushedRows = pushFoods.size + pushLogs.size + (if (pushTarget != null) 1 else 0),
                serverNow = pull.serverNow,
            )
        } catch (t: Throwable) {
            SyncResult.Error(message = t.message ?: "sync failed", cause = t)
        }
    }
}
