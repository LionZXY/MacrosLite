package uk.kulikov.macroslite.ui.home

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.domain.model.Meal

@Composable
fun HomeScreen(
    date: LocalDate,
    onPickDate: (LocalDate) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onAddFood: (Meal) -> Unit,
) {
    Text("Home placeholder for $date")
}
