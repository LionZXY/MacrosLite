package uk.kulikov.macroslite.ui.add

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.domain.model.Meal

@Composable
fun SearchScreen(
    date: LocalDate,
    meal: Meal,
    onPick: (String) -> Unit,
) {
    Text("Search placeholder")
}
