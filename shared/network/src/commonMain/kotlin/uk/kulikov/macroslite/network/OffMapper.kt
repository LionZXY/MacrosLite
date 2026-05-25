package uk.kulikov.macroslite.network

import uk.kulikov.macroslite.domain.model.Food

fun OffProduct.toFood(idForNew: String, now: Long): Food {
    val n = nutriments
    val kcal = n?.energyKcal100g ?: (n?.energyKj100g?.let { it / 4.184 }) ?: 0.0
    return Food(
        id = idForNew,
        source = "off",
        offBarcode = code,
        name = productName?.takeIf { it.isNotBlank() } ?: (code ?: "Unknown"),
        brand = brands?.split(",")?.firstOrNull()?.trim(),
        per100gCalories = kcal,
        per100gProteinG = n?.proteins100g ?: 0.0,
        per100gFatG = n?.fat100g ?: 0.0,
        per100gCarbsG = n?.carbohydrates100g ?: 0.0,
        imageUrl = imageUrl,
        updatedAt = now,
        deleted = false,
    )
}
