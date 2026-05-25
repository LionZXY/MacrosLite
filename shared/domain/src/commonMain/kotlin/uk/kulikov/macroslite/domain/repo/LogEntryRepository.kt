package uk.kulikov.macroslite.domain.repo

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.IdGen
import uk.kulikov.macroslite.domain.NowMillis
import uk.kulikov.macroslite.domain.model.LogEntry
import uk.kulikov.macroslite.domain.toDomain

class LogEntryRepository(
    private val db: MacrosDatabase,
    private val now: NowMillis,
    private val ids: IdGen,
    private val io: CoroutineDispatcher = Dispatchers.Default,
) {
    fun observeByDate(date: LocalDate): Flow<List<LogEntry>> =
        db.macrosQueries.selectLogEntriesByDate(date.toString())
            .asFlow().mapToList(io).map { it.map { r -> r.toDomain() } }

    suspend fun byDateRange(from: LocalDate, to: LocalDate): List<LogEntry> = withContext(io) {
        db.macrosQueries.selectLogEntriesByDateRange(from.toString(), to.toString())
            .executeAsList().map { it.toDomain() }
    }

    suspend fun upsert(entry: LogEntry): LogEntry = withContext(io) {
        val saved = entry.copy(
            id = entry.id.ifEmpty { ids.next() },
            updatedAt = now.now(),
        )
        db.macrosQueries.upsertLogEntry(
            id = saved.id, date = saved.date.toString(), meal = saved.meal.name,
            food_id = saved.foodId, grams = saved.grams, updated_at = saved.updatedAt,
            deleted = if (saved.deleted) 1L else 0L,
        )
        saved
    }

    suspend fun softDelete(id: String) = withContext(io) {
        db.macrosQueries.markLogEntryDeleted(updated_at = now.now(), id = id)
    }
}
