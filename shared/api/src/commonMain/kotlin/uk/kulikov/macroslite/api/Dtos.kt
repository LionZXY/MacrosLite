package uk.kulikov.macroslite.api

import kotlinx.serialization.Serializable

@Serializable
data class FoodDto(
    val id: String,
    val source: String,
    val offBarcode: String?,
    val name: String,
    val brand: String?,
    val per100gCalories: Double,
    val per100gProteinG: Double,
    val per100gFatG: Double,
    val per100gCarbsG: Double,
    val imageUrl: String?,
    val updatedAt: Long,
    val deleted: Boolean,
)

@Serializable
data class LogEntryDto(
    val id: String,
    val date: String,
    val meal: String,
    val foodId: String,
    val grams: Double,
    val updatedAt: Long,
    val deleted: Boolean,
)

@Serializable
data class DailyTargetDto(
    val caloriesKcal: Int,
    val proteinG: Int,
    val fatG: Int,
    val carbsG: Int,
    val updatedAt: Long,
)

@Serializable
data class SyncPullResponse(
    val foods: List<FoodDto>,
    val logEntries: List<LogEntryDto>,
    val dailyTarget: DailyTargetDto?,
    val serverNow: Long,
)

@Serializable
data class SyncPushRequest(
    val foods: List<FoodDto>,
    val logEntries: List<LogEntryDto>,
    val dailyTarget: DailyTargetDto?,
)

@Serializable
data class SyncPushResponse(val serverNow: Long)
