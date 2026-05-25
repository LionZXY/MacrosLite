package uk.kulikov.macroslite.ui.add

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
import uk.kulikov.macroslite.domain.model.Meal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarcodeEntryScreen(
    date: LocalDate, meal: Meal,
    onFoundFood: (String) -> Unit, onNotFound: (String) -> Unit,
) {
    val container = LocalAppContainer.current
    val sync = LocalSyncController.current
    var barcode by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Scaffold(topBar = { TopAppBar(title = { Text("Barcode") }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = barcode, onValueChange = { barcode = it.filter(Char::isDigit) },
                label = { Text("Barcode") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = {
                status = "Looking up…"
                scope.launch {
                    val local = container.foodRepo.byBarcode(barcode)
                    if (local != null) { onFoundFood(local.id); return@launch }
                    val cache = container.offCache()
                    val resp = runCatching { cache?.lookupBarcode(barcode) }.getOrNull()
                    val product = resp?.product
                    if (product == null) { status = "Not found"; onNotFound(barcode); return@launch }
                    val saved = container.foodRepo.upsert(
                        Food(
                            id = container.ids.next(), source = "off",
                            offBarcode = product.code, name = product.productName ?: barcode,
                            brand = product.brands?.split(",")?.firstOrNull()?.trim(),
                            per100gCalories = product.nutriments?.energyKcal100g ?: 0.0,
                            per100gProteinG = product.nutriments?.proteins100g ?: 0.0,
                            per100gFatG = product.nutriments?.fat100g ?: 0.0,
                            per100gCarbsG = product.nutriments?.carbohydrates100g ?: 0.0,
                            imageUrl = product.imageUrl, updatedAt = 0L, deleted = false,
                        )
                    )
                    sync.mutationHappened()
                    onFoundFood(saved.id)
                }
            }, enabled = barcode.length >= 6, modifier = Modifier.fillMaxWidth()) { Text("Look up") }
            status?.let { Text(it) }
        }
    }
}
