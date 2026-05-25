package uk.kulikov.macroslite.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import uk.kulikov.macroslite.LocalAppContainer
import uk.kulikov.macroslite.LocalSyncController
import uk.kulikov.macroslite.core.rememberViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val container = LocalAppContainer.current
    val sync = LocalSyncController.current
    val vm = rememberViewModel { SettingsViewModel(container) }
    val state by vm.state.collectAsState()

    Scaffold(topBar = { TopAppBar(title = { Text("Settings") }) }) { padding ->
        Column(
            Modifier.padding(padding).padding(16.dp).fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Daily targets", style = MaterialTheme.typography.titleMedium)
            NumField("Calories (kcal)", state.targetCals, vm::onCals)
            NumField("Protein (g)", state.targetProtein, vm::onProtein)
            NumField("Fat (g)", state.targetFat, vm::onFat)
            NumField("Carbohydrates (g)", state.targetCarbs, vm::onCarbs)

            HorizontalDivider()
            Text("Server", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(value = state.serverUrl, onValueChange = vm::onServerUrl, label = { Text("Base URL") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = state.serverUser, onValueChange = vm::onServerUser, label = { Text("User") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = state.serverPass, onValueChange = vm::onServerPass, label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = vm::testServer) { Text("Test connection") }
                Button(onClick = { vm.save(); sync.requestSync() }) { Text("Sync now") }
            }
            state.testServerResult?.let { Text(it) }
            state.syncBanner?.let { Text(it) }

            HorizontalDivider()
            Text("OpenFoodFacts", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(value = state.offUser, onValueChange = vm::onOffUser, label = { Text("User") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = state.offPass, onValueChange = vm::onOffPass, label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())

            Spacer(Modifier.height(16.dp))
            Button(onClick = vm::save, modifier = Modifier.fillMaxWidth()) { Text("Save") }
        }
    }
}

@Composable
private fun NumField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}
