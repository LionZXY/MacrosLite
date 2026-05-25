package uk.kulikov.macroslite.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import uk.kulikov.macroslite.LocalAppContainer
import uk.kulikov.macroslite.core.rememberViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(onOpenDate: (LocalDate) -> Unit) {
    val container = LocalAppContainer.current
    val vm = rememberViewModel { HistoryViewModel(container) }
    val days by vm.state.collectAsState()

    Scaffold(topBar = { TopAppBar(title = { Text("History") }) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp)) {
            items(days, key = { it.date.toString() }) { d ->
                Card(Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { onOpenDate(d.date) }) {
                    Column(Modifier.padding(12.dp)) {
                        Text(d.date.toString(), style = MaterialTheme.typography.titleMedium)
                        Text("${d.kcal.toInt()} kcal · ${d.entryCount} entries")
                        Text("C ${d.carbs.toInt()}g · P ${d.protein.toInt()}g · F ${d.fat.toInt()}g",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
