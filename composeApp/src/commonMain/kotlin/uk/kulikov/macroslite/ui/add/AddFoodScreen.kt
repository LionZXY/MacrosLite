package uk.kulikov.macroslite.ui.add

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.domain.model.Meal

@Composable
fun AddFoodScreen(
    date: LocalDate,
    meal: Meal,
    onBarcode: () -> Unit,
    onSearch: () -> Unit,
    onManual: () -> Unit,
) {
    Text("AddFood placeholder")
}
