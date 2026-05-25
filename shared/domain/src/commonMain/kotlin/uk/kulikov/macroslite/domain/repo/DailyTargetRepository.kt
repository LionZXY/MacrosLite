package uk.kulikov.macroslite.domain.repo

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOneOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.NowMillis
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.domain.toDomain

class DailyTargetRepository(
    private val db: MacrosDatabase,
    private val now: NowMillis,
    private val io: CoroutineDispatcher = Dispatchers.Default,
) {
    fun observe(): Flow<DailyTarget?> =
        db.macrosQueries.selectDailyTarget().asFlow().mapToOneOrNull(io)
            .map { it?.toDomain() }

    suspend fun get(): DailyTarget? = withContext(io) {
        db.macrosQueries.selectDailyTarget().executeAsOneOrNull()?.toDomain()
    }

    suspend fun upsert(t: DailyTarget): DailyTarget = withContext(io) {
        val saved = t.copy(updatedAt = now.now())
        db.macrosQueries.upsertDailyTarget(
            calories_kcal = saved.caloriesKcal.toLong(),
            protein_g = saved.proteinG.toLong(),
            fat_g = saved.fatG.toLong(),
            carbs_g = saved.carbsG.toLong(),
            updated_at = saved.updatedAt,
        )
        saved
    }

    suspend fun seedIfMissing(default: DailyTarget) = withContext(io) {
        if (get() == null) upsert(default)
    }
}
