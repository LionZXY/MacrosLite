package uk.kulikov.macroslite.ui.home

import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.AppContainer
import uk.kulikov.macroslite.core.ViewModel
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.domain.model.Food
import uk.kulikov.macroslite.domain.model.LogEntry
import uk.kulikov.macroslite.domain.model.Meal

data class HomeMealEntry(
    val entry: LogEntry,
    val food: Food?,
) {
    val kcal get() = food?.let { it.per100gCalories * entry.grams / 100.0 } ?: 0.0
    val protein get() = food?.let { it.per100gProteinG * entry.grams / 100.0 } ?: 0.0
    val fat get() = food?.let { it.per100gFatG * entry.grams / 100.0 } ?: 0.0
    val carbs get() = food?.let { it.per100gCarbsG * entry.grams / 100.0 } ?: 0.0
}

data class HomeUiState(
    val date: LocalDate,
    val target: DailyTarget = DailyTarget.SCREENSHOT_DEFAULT,
    val entriesByMeal: Map<Meal, List<HomeMealEntry>> = Meal.entries.associateWith { emptyList() },
) {
    val totalKcal: Double get() = entriesByMeal.values.flatten().sumOf { it.kcal }
    val totalProtein: Double get() = entriesByMeal.values.flatten().sumOf { it.protein }
    val totalFat: Double get() = entriesByMeal.values.flatten().sumOf { it.fat }
    val totalCarbs: Double get() = entriesByMeal.values.flatten().sumOf { it.carbs }
}

class HomeViewModel(
    private val app: AppContainer,
    initialDate: LocalDate,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState(date = initialDate))
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init { observe(initialDate) }

    fun setDate(d: LocalDate) {
        _state.update { it.copy(date = d) }
        observe(d)
    }

    fun delete(entryId: String) {
        scope.launch { app.logRepo.softDelete(entryId) }
    }

    private var watcher: Job? = null
    private fun observe(date: LocalDate) {
        watcher?.cancel()
        watcher = scope.launch {
            combine(
                app.logRepo.observeByDate(date),
                app.foodRepo.observeAll(),
                app.targetRepo.observe(),
            ) { entries, foods, target ->
                val foodById = foods.associateBy { it.id }
                val byMeal = entries.groupBy { it.meal }
                    .mapValues { (_, list) -> list.map { HomeMealEntry(it, foodById[it.foodId]) } }
                val full = Meal.entries.associateWith { byMeal[it].orEmpty() }
                HomeUiState(date = date, target = target ?: DailyTarget.SCREENSHOT_DEFAULT, entriesByMeal = full)
            }.collect { ui -> _state.value = ui }
        }
    }
}
