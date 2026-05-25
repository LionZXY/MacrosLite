package uk.kulikov.macroslite.ui.history

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import uk.kulikov.macroslite.AppContainer
import uk.kulikov.macroslite.core.ViewModel

data class HistoryDay(
    val date: LocalDate,
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val entryCount: Int,
)

class HistoryViewModel(private val app: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow<List<HistoryDay>>(emptyList())
    val state: StateFlow<List<HistoryDay>> = _state.asStateFlow()

    init {
        scope.launch {
            val today = kotlinx.datetime.Clock.System.todayIn(TimeZone.currentSystemDefault())
            val from = today.minus(DatePeriod(days = 60))
            val entries = app.logRepo.byDateRange(from, today)
            val foodMap = mutableMapOf<String, uk.kulikov.macroslite.domain.model.Food>()
            // resolve foods one by one (cheap, ids are limited)
            entries.map { it.foodId }.toSet().forEach { id ->
                app.foodRepo.byId(id)?.let { foodMap[id] = it }
            }
            val byDate = entries.groupBy { it.date }
            _state.value = byDate.entries
                .sortedByDescending { (d, _) -> d }
                .map { (d, list) ->
                val items = list.map { e ->
                    val f = foodMap[e.foodId]
                    Quad(
                        f?.let { food -> food.per100gCalories * e.grams / 100.0 } ?: 0.0,
                        f?.let { food -> food.per100gProteinG * e.grams / 100.0 } ?: 0.0,
                        f?.let { food -> food.per100gFatG * e.grams / 100.0 } ?: 0.0,
                        f?.let { food -> food.per100gCarbsG * e.grams / 100.0 } ?: 0.0,
                    )
                }
                HistoryDay(d,
                    kcal = items.sumOf { it.a },
                    protein = items.sumOf { it.b },
                    fat = items.sumOf { it.c },
                    carbs = items.sumOf { it.d },
                    entryCount = list.size,
                )
            }
        }
    }

    private data class Quad(val a: Double, val b: Double, val c: Double, val d: Double)
}
