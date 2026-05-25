package uk.kulikov.macroslite.ui.portion

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.domain.model.Meal

@Composable
fun PortionScreen(
    date: LocalDate,
    meal: Meal,
    foodId: String,
    onAdded: () -> Unit,
) {
    Text("Portion placeholder for $foodId")
}
