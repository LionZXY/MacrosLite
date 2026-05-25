package uk.kulikov.macroslite.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import uk.kulikov.macroslite.LocalAppContainer
import uk.kulikov.macroslite.LocalSyncController
import uk.kulikov.macroslite.core.rememberViewModel
import uk.kulikov.macroslite.domain.model.Meal

private val Brand = Color(0xFFFF6E5B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    date: LocalDate,
    onPickDate: (LocalDate) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onAddFood: (Meal) -> Unit,
) {
    val container = LocalAppContainer.current
    val sync = LocalSyncController.current
    val vm = rememberViewModel { HomeViewModel(container, date) }
    val state by vm.state.collectAsState()

    val today = kotlinx.datetime.Clock.System.todayIn(TimeZone.currentSystemDefault())
    val title = if (state.date == today) "Today" else state.date.toString()

    Scaffold(
        topBar = {
            Column(Modifier.background(Brand)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { onPickDate(state.date.minus(DatePeriod(days = 1))) }) {
                        Icon(Icons.Default.ChevronLeft, null, tint = Color.White)
                    }
                    Text(
                        title,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    IconButton(onClick = { onPickDate(state.date.plus(DatePeriod(days = 1))) }) {
                        Icon(Icons.Default.ChevronRight, null, tint = Color.White)
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.MoreVert, null, tint = Color.White)
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = false,
                    onClick = onOpenSettings,
                    icon = { Icon(Icons.Default.Person, null) },
                    label = { Text("Profile") },
                )
                NavigationBarItem(
                    selected = false,
                    onClick = onOpenHistory,
                    icon = { Icon(Icons.Default.PieChart, null) },
                    label = { Text("Stats") },
                )
                NavigationBarItem(
                    selected = true,
                    onClick = { /* already home */ },
                    icon = { Icon(Icons.Default.Book, null) },
                    label = { Text("Diary") },
                )
                NavigationBarItem(
                    selected = false,
                    onClick = onOpenSettings,
                    icon = { Icon(Icons.Default.Settings, null) },
                    label = { Text("Settings") },
                )
            }
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize()) {
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Box(Modifier.weight(1f)) { MacroBar("Carbohydrate", state.totalCarbs, state.target.carbsG, MacroColors.Carbs) }
                        Box(Modifier.weight(1f)) { MacroBar("Protein", state.totalProtein, state.target.proteinG, MacroColors.Protein) }
                        Box(Modifier.weight(1f)) { MacroBar("Fat", state.totalFat, state.target.fatG, MacroColors.Fat) }
                    }
                    LinearProgressIndicator(
                        progress = { ((state.totalKcal / state.target.caloriesKcal).coerceIn(0.0, 1.0)).toFloat() },
                        color = MacroColors.Kcal,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    )
                    Text(
                        "${state.totalKcal.toInt()} / ${state.target.caloriesKcal} kcal",
                        color = MacroColors.Kcal,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
            items(Meal.entries) { meal ->
                MealCard(
                    meal = meal,
                    entries = state.entriesByMeal[meal].orEmpty(),
                    target = state.target,
                    onAdd = { onAddFood(meal) },
                    onDelete = { id ->
                        vm.delete(id)
                        sync.mutationHappened()
                    },
                )
            }
        }
    }
}
