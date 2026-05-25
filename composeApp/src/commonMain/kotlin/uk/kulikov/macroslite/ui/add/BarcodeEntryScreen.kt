package uk.kulikov.macroslite.ui.add

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.domain.model.Meal

@Composable
fun BarcodeEntryScreen(
    date: LocalDate,
    meal: Meal,
    onFoundFood: (String) -> Unit,
    onNotFound: (String) -> Unit,
) {
    Text("BarcodeEntry placeholder")
}
