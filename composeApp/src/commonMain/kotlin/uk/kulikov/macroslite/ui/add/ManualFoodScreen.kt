package uk.kulikov.macroslite.ui.add

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import uk.kulikov.macroslite.domain.model.Meal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualFoodScreen(
    date: LocalDate, meal: Meal, prefillBarcode: String?,
    onSaved: (String) -> Unit,
) {
    val container = LocalAppContainer.current
    val sync = LocalSyncController.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf(prefillBarcode ?: "") }
    var cals by remember { mutableStateOf("") }
    var prot by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var carb by remember { mutableStateOf("") }
    var contribute by remember { mutableStateOf(prefillBarcode != null) }
    var status by remember { mutableStateOf<String?>(null) }

    Scaffold(topBar = { TopAppBar(title = { Text("New food") }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            field("Name", name) { name = it }
            field("Brand", brand) { brand = it }
            field("Barcode", barcode, KeyboardType.Number) { barcode = it.filter(Char::isDigit) }
            field("Calories per 100g", cals, KeyboardType.Decimal) { cals = it.filter { ch -> ch.isDigit() || ch == '.' } }
            field("Protein per 100g", prot, KeyboardType.Decimal) { prot = it.filter { ch -> ch.isDigit() || ch == '.' } }
            field("Fat per 100g", fat, KeyboardType.Decimal) { fat = it.filter { ch -> ch.isDigit() || ch == '.' } }
            field("Carbs per 100g", carb, KeyboardType.Decimal) { carb = it.filter { ch -> ch.isDigit() || ch == '.' } }
            if (barcode.isNotBlank()) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = contribute, onCheckedChange = { contribute = it })
                    Text("Contribute to OpenFoodFacts")
                }
            }
            Button(onClick = {
                if (name.isBlank()) { status = "Name required"; return@Button }
                scope.launch {
                    val food = container.foodRepo.upsert(Food(
                        id = container.ids.next(),
                        source = if (barcode.isNotBlank()) "custom" else "custom",
                        offBarcode = barcode.ifBlank { null },
                        name = name.trim(), brand = brand.ifBlank { null },
                        per100gCalories = cals.toDoubleOrNull() ?: 0.0,
                        per100gProteinG = prot.toDoubleOrNull() ?: 0.0,
                        per100gFatG = fat.toDoubleOrNull() ?: 0.0,
                        per100gCarbsG = carb.toDoubleOrNull() ?: 0.0,
                        imageUrl = null, updatedAt = 0L, deleted = false,
                    ))
                    if (contribute && barcode.isNotBlank()) {
                        runCatching {
                            container.offApi()?.addProduct(
                                barcode, name.trim(), brand.ifBlank { null },
                                cals.toDoubleOrNull() ?: 0.0,
                                prot.toDoubleOrNull() ?: 0.0,
                                fat.toDoubleOrNull() ?: 0.0,
                                carb.toDoubleOrNull() ?: 0.0,
                            )
                        }
                    }
                    sync.mutationHappened()
                    onSaved(food.id)
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Save") }
            status?.let { Text(it) }
        }
    }
}

@Composable
private fun field(label: String, value: String, kt: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = kt), modifier = Modifier.fillMaxWidth())
}
