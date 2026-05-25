package uk.kulikov.macroslite.ui.add

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.domain.model.Meal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFoodScreen(
    date: LocalDate, meal: Meal,
    onBarcode: () -> Unit, onSearch: () -> Unit, onManual: () -> Unit,
) {
    Scaffold(topBar = { TopAppBar(title = { Text("Add to ${meal.name.lowercase()}") }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onBarcode, modifier = Modifier.fillMaxWidth()) { Text("Enter barcode") }
            Button(onClick = onSearch, modifier = Modifier.fillMaxWidth()) { Text("Search") }
            Button(onClick = onManual, modifier = Modifier.fillMaxWidth()) { Text("Add new food manually") }
        }
    }
}
