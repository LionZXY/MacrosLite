package uk.kulikov.macroslite.ui.portion

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.LocalAppContainer
import uk.kulikov.macroslite.LocalSyncController
import uk.kulikov.macroslite.domain.model.Food
import uk.kulikov.macroslite.domain.model.LogEntry
import uk.kulikov.macroslite.domain.model.Meal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortionScreen(date: LocalDate, meal: Meal, foodId: String, onAdded: () -> Unit) {
    val container = LocalAppContainer.current
    val sync = LocalSyncController.current
    val scope = rememberCoroutineScope()
    var food by remember { mutableStateOf<Food?>(null) }
    var gramsText by remember { mutableStateOf("100") }

    LaunchedEffect(foodId) { food = container.foodRepo.byId(foodId) }

    val grams = gramsText.toDoubleOrNull() ?: 0.0
    val f = food
    val kcal = f?.let { it.per100gCalories * grams / 100.0 } ?: 0.0
    val prot = f?.let { it.per100gProteinG * grams / 100.0 } ?: 0.0
    val fat  = f?.let { it.per100gFatG * grams / 100.0 } ?: 0.0
    val carb = f?.let { it.per100gCarbsG * grams / 100.0 } ?: 0.0

    Scaffold(topBar = { TopAppBar(title = { Text("Portion") }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(f?.name ?: "Loading…", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = gramsText, onValueChange = { gramsText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("Grams") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Card { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Calories: ${kcal.toInt()} kcal")
                Text("Protein:  ${prot.toInt()} g")
                Text("Fat:      ${fat.toInt()} g")
                Text("Carbs:    ${carb.toInt()} g")
            } }
            Button(
                enabled = f != null && grams > 0,
                onClick = {
                    scope.launch {
                        container.logRepo.upsert(LogEntry(
                            id = "", date = date, meal = meal, foodId = foodId,
                            grams = grams, updatedAt = 0L, deleted = false,
                        ))
                        sync.mutationHappened()
                        onAdded()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Add to ${meal.name.lowercase()}") }
        }
    }
}
