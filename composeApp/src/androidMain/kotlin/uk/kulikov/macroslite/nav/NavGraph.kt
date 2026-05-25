package uk.kulikov.macroslite.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.navigation3.runtime.entry
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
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
    val backStack: SnapshotStateList<androidx.navigation3.runtime.NavKey> =
        remember { mutableStateListOf(Route.Home(initialIsoDate)) }
    NavDisplay(
        backStack = backStack,
        onBack = { count -> repeat(count) { backStack.removeLastOrNull() } },
        entryProvider = entryProvider {
            entry<Route.Home> { key ->
                HomeScreen(
                    date = LocalDate.parse(key.isoDate),
                    onPickDate = { d -> backStack.add(Route.Home(d.toString())) },
                    onOpenSettings = { backStack.add(Route.Settings) },
                    onOpenHistory = { backStack.add(Route.History) },
                    onAddFood = { meal -> backStack.add(Route.AddFood(key.isoDate, meal.name)) },
                )
            }
            entry<Route.History> {
                HistoryScreen(onOpenDate = { d -> backStack.add(Route.Home(d.toString())) })
            }
            entry<Route.AddFood> { key ->
                AddFoodScreen(
                    date = LocalDate.parse(key.isoDate), meal = Meal.valueOf(key.meal),
                    onBarcode = { backStack.add(Route.BarcodeEntry(key.isoDate, key.meal)) },
                    onSearch = { backStack.add(Route.Search(key.isoDate, key.meal)) },
                    onManual = { backStack.add(Route.ManualFood(key.isoDate, key.meal)) },
                )
            }
            entry<Route.BarcodeEntry> { key ->
                BarcodeEntryScreen(
                    date = LocalDate.parse(key.isoDate), meal = Meal.valueOf(key.meal),
                    onFoundFood = { foodId -> backStack.add(Route.Portion(key.isoDate, key.meal, foodId)) },
                    onNotFound = { code -> backStack.add(Route.ManualFood(key.isoDate, key.meal, code)) },
                )
            }
            entry<Route.Search> { key ->
                SearchScreen(
                    date = LocalDate.parse(key.isoDate), meal = Meal.valueOf(key.meal),
                    onPick = { foodId -> backStack.add(Route.Portion(key.isoDate, key.meal, foodId)) },
                )
            }
            entry<Route.ManualFood> { key ->
                ManualFoodScreen(
                    date = LocalDate.parse(key.isoDate), meal = Meal.valueOf(key.meal),
                    prefillBarcode = key.prefillBarcode,
                    onSaved = { foodId -> backStack.add(Route.Portion(key.isoDate, key.meal, foodId)) },
                )
            }
            entry<Route.Portion> { key ->
                PortionScreen(
                    date = LocalDate.parse(key.isoDate), meal = Meal.valueOf(key.meal), foodId = key.foodId,
                    onAdded = { repeat(backStack.size - 1) { backStack.removeLastOrNull() } },
                )
            }
            entry<Route.Settings> { SettingsScreen() }
        },
    )
}
