package uk.kulikov.macroslite.ui.add

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.LocalAppContainer
import uk.kulikov.macroslite.LocalSyncController
import uk.kulikov.macroslite.domain.model.Food
import uk.kulikov.macroslite.domain.model.Meal
import uk.kulikov.macroslite.network.toFood

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(date: LocalDate, meal: Meal, onPick: (String) -> Unit) {
    val container = LocalAppContainer.current
    val sync = LocalSyncController.current
    var q by remember { mutableStateOf("") }
    var localHits by remember { mutableStateOf<List<Food>>(emptyList()) }
    var remoteHits by remember { mutableStateOf<List<Food>>(emptyList()) }
    val scope = rememberCoroutineScope()

    Scaffold(topBar = { TopAppBar(title = { Text("Search") }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = q, onValueChange = { q = it }, label = { Text("Query") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = {
                scope.launch {
                    localHits = container.foodRepo.search(q)
                    val cache = container.offCache()
                    remoteHits = runCatching { cache?.search(q)?.products.orEmpty().map { it.toFood(container.ids.next(), container.now.now()) } }.getOrDefault(emptyList())
                }
            }, enabled = q.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Search") }
            LazyColumn(Modifier.weight(1f)) {
                if (localHits.isNotEmpty()) {
                    item { Text("Saved (${localHits.size})", style = MaterialTheme.typography.titleSmall) }
                    items(localHits, key = { "L:" + it.id }) { f -> ResultRow(f) { onPick(f.id) } }
                }
                if (remoteHits.isNotEmpty()) {
                    item { Text("OpenFoodFacts (${remoteHits.size})", style = MaterialTheme.typography.titleSmall) }
                    items(remoteHits, key = { "R:" + it.offBarcode + it.id }) { f ->
                        ResultRow(f) {
                            scope.launch {
                                val saved = container.foodRepo.upsert(f)
                                sync.mutationHappened()
                                onPick(saved.id)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultRow(f: Food, onPick: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable(onClick = onPick)) {
        Column(Modifier.padding(12.dp)) {
            Text(f.name, style = MaterialTheme.typography.titleMedium)
            Text("${f.brand ?: "—"}  ·  ${f.per100gCalories.toInt()} kcal/100g",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}
