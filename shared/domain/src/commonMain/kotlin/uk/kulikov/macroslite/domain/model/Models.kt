package uk.kulikov.macroslite.domain.model

import kotlinx.datetime.LocalDate

enum class Meal { BREAKFAST, LUNCH, DINNER }

data class Food(
    val id: String,
    val source: String,           // "off" | "custom"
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

data class LogEntry(
    val id: String,
    val date: LocalDate,
    val meal: Meal,
    val foodId: String,
    val grams: Double,
    val updatedAt: Long,
    val deleted: Boolean,
)

data class DailyTarget(
    val caloriesKcal: Int,
    val proteinG: Int,
    val fatG: Int,
    val carbsG: Int,
    val updatedAt: Long,
) {
    companion object {
        val SCREENSHOT_DEFAULT = DailyTarget(2300, 115, 77, 288, 0L)
    }
}
