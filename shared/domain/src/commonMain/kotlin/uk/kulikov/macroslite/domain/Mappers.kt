package uk.kulikov.macroslite.domain

import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.api.DailyTargetDto
import uk.kulikov.macroslite.api.FoodDto
import uk.kulikov.macroslite.api.LogEntryDto
import uk.kulikov.macroslite.db.Daily_target as DbDailyTarget
import uk.kulikov.macroslite.db.Food as DbFood
import uk.kulikov.macroslite.db.Log_entry as DbLogEntry
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.domain.model.Food
import uk.kulikov.macroslite.domain.model.LogEntry
import uk.kulikov.macroslite.domain.model.Meal

// ---- DB → Domain ----
fun DbFood.toDomain() = Food(
    id, source, off_barcode, name, brand,
    per_100g_calories, per_100g_protein_g, per_100g_fat_g, per_100g_carbs_g,
    image_url, updated_at, deleted == 1L,
)

fun DbLogEntry.toDomain() = LogEntry(
    id = id,
    date = LocalDate.parse(date),
    meal = Meal.valueOf(meal),
    foodId = food_id,
    grams = grams,
    updatedAt = updated_at,
    deleted = deleted == 1L,
)

fun DbDailyTarget.toDomain() = DailyTarget(
    caloriesKcal = calories_kcal.toInt(),
    proteinG = protein_g.toInt(),
    fatG = fat_g.toInt(),
    carbsG = carbs_g.toInt(),
    updatedAt = updated_at,
)

// ---- Domain → DTO ----
fun Food.toDto() = FoodDto(
    id, source, offBarcode, name, brand,
    per100gCalories, per100gProteinG, per100gFatG, per100gCarbsG,
    imageUrl, updatedAt, deleted,
)

fun LogEntry.toDto() = LogEntryDto(
    id, date.toString(), meal.name, foodId, grams, updatedAt, deleted,
)

fun DailyTarget.toDto() = DailyTargetDto(
    caloriesKcal, proteinG, fatG, carbsG, updatedAt,
)

// ---- DTO → Domain ----
fun FoodDto.toDomain() = Food(
    id, source, offBarcode, name, brand,
    per100gCalories, per100gProteinG, per100gFatG, per100gCarbsG,
    imageUrl, updatedAt, deleted,
)

fun LogEntryDto.toDomain() = LogEntry(
    id, LocalDate.parse(date), Meal.valueOf(meal), foodId, grams, updatedAt, deleted,
)

fun DailyTargetDto.toDomain() = DailyTarget(
    caloriesKcal, proteinG, fatG, carbsG, updatedAt,
)
