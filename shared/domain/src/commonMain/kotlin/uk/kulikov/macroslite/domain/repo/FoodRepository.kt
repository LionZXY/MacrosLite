package uk.kulikov.macroslite.domain.repo

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.IdGen
import uk.kulikov.macroslite.domain.NowMillis
import uk.kulikov.macroslite.domain.model.Food
import uk.kulikov.macroslite.domain.toDomain

class FoodRepository(
    private val db: MacrosDatabase,
    private val now: NowMillis,
    private val ids: IdGen,
    private val io: CoroutineDispatcher = Dispatchers.Default,
) {
    fun observeAll(): Flow<List<Food>> =
        db.macrosQueries.selectAllFoods().asFlow().mapToList(io).map { it.map { r -> r.toDomain() } }

    suspend fun byId(id: String): Food? = withContext(io) {
        db.macrosQueries.selectFoodById(id).executeAsOneOrNull()?.toDomain()
    }

    suspend fun byBarcode(barcode: String): Food? = withContext(io) {
        db.macrosQueries.selectFoodByBarcode(barcode).executeAsOneOrNull()?.toDomain()
    }

    suspend fun search(query: String): List<Food> = withContext(io) {
        if (query.isBlank()) emptyList()
        else db.macrosQueries.searchFoodsByName(query).executeAsList().map { it.toDomain() }
    }

    suspend fun upsert(food: Food): Food = withContext(io) {
        val saved = food.copy(updatedAt = now.now())
        db.macrosQueries.upsertFood(
            id = saved.id, source = saved.source, off_barcode = saved.offBarcode,
            name = saved.name, brand = saved.brand,
            per_100g_calories = saved.per100gCalories, per_100g_protein_g = saved.per100gProteinG,
            per_100g_fat_g = saved.per100gFatG, per_100g_carbs_g = saved.per100gCarbsG,
            image_url = saved.imageUrl, updated_at = saved.updatedAt,
            deleted = if (saved.deleted) 1L else 0L,
        )
        saved
    }

    suspend fun create(food: Food): Food = upsert(food.copy(id = food.id.ifEmpty { ids.next() }))

    suspend fun softDelete(id: String) = withContext(io) {
        db.macrosQueries.markFoodDeleted(updated_at = now.now(), id = id)
    }
}
