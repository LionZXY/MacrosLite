package uk.kulikov.macroslite.nav

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

sealed interface Route : NavKey {
    @Serializable data class Home(val isoDate: String) : Route
    @Serializable data object History : Route
    @Serializable data class AddFood(val isoDate: String, val meal: String) : Route
    @Serializable data class BarcodeEntry(val isoDate: String, val meal: String) : Route
    @Serializable data class Search(val isoDate: String, val meal: String) : Route
    @Serializable data class ManualFood(val isoDate: String, val meal: String, val prefillBarcode: String? = null) : Route
    @Serializable data class Portion(val isoDate: String, val meal: String, val foodId: String) : Route
    @Serializable data object Settings : Route
}
