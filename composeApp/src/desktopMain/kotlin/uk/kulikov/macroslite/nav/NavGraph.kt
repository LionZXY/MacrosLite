package uk.kulikov.macroslite.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.domain.model.Meal
import uk.kulikov.macroslite.ui.add.AddFoodScreen
import uk.kulikov.macroslite.ui.add.BarcodeEntryScreen
import uk.kulikov.macroslite.ui.add.ManualFoodScreen
import uk.kulikov.macroslite.ui.add.SearchScreen
import uk.kulikov.macroslite.ui.history.HistoryScreen
import uk.kulikov.macroslite.ui.home.HomeScreen
import uk.kulikov.macroslite.ui.portion.PortionScreen
import uk.kulikov.macroslite.ui.settings.SettingsScreen

@Composable
actual fun MacrosNavGraph(initialIsoDate: String) {
    val backStack = remember { mutableStateListOf<Route>(Route.Home(initialIsoDate)) }
    val current = backStack.lastOrNull() ?: Route.Home(initialIsoDate)

    @Suppress("UNUSED_EXPRESSION")
    when (val route = current) {
        is Route.Home -> HomeScreen(
            date = LocalDate.parse(route.isoDate),
            onPickDate = { d -> backStack.add(Route.Home(d.toString())) },
            onOpenSettings = { backStack.add(Route.Settings) },
            onOpenHistory = { backStack.add(Route.History) },
            onAddFood = { meal -> backStack.add(Route.AddFood(route.isoDate, meal.name)) },
        )
        is Route.History -> HistoryScreen(
            onOpenDate = { d -> backStack.add(Route.Home(d.toString())) }
        )
        is Route.AddFood -> AddFoodScreen(
            date = LocalDate.parse(route.isoDate), meal = Meal.valueOf(route.meal),
            onBarcode = { backStack.add(Route.BarcodeEntry(route.isoDate, route.meal)) },
            onSearch = { backStack.add(Route.Search(route.isoDate, route.meal)) },
            onManual = { backStack.add(Route.ManualFood(route.isoDate, route.meal)) },
        )
        is Route.BarcodeEntry -> BarcodeEntryScreen(
            date = LocalDate.parse(route.isoDate), meal = Meal.valueOf(route.meal),
            onFoundFood = { foodId -> backStack.add(Route.Portion(route.isoDate, route.meal, foodId)) },
            onNotFound = { code -> backStack.add(Route.ManualFood(route.isoDate, route.meal, code)) },
        )
        is Route.Search -> SearchScreen(
            date = LocalDate.parse(route.isoDate), meal = Meal.valueOf(route.meal),
            onPick = { foodId -> backStack.add(Route.Portion(route.isoDate, route.meal, foodId)) },
        )
        is Route.ManualFood -> ManualFoodScreen(
            date = LocalDate.parse(route.isoDate), meal = Meal.valueOf(route.meal),
            prefillBarcode = route.prefillBarcode,
            onSaved = { foodId -> backStack.add(Route.Portion(route.isoDate, route.meal, foodId)) },
        )
        is Route.Portion -> PortionScreen(
            date = LocalDate.parse(route.isoDate), meal = Meal.valueOf(route.meal), foodId = route.foodId,
            onAdded = { repeat(backStack.size - 1) { backStack.removeLastOrNull() } },
        )
        Route.Settings -> SettingsScreen()
    }
}
