package uk.kulikov.macroslite.ui.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uk.kulikov.macroslite.AppContainer
import uk.kulikov.macroslite.core.ViewModel
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.network.OffCredentials
import uk.kulikov.macroslite.network.ServerCredentials

data class SettingsUiState(
    val serverUrl: String = "",
    val serverUser: String = "",
    val serverPass: String = "",
    val offUser: String = "",
    val offPass: String = "",
    val targetCals: String = "",
    val targetProtein: String = "",
    val targetFat: String = "",
    val targetCarbs: String = "",
    val testServerResult: String? = null,
    val syncBanner: String? = null,
)

class SettingsViewModel(private val app: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        scope.launch {
            val srv = app.settings.getServerCredentials()
            val off = app.settings.getOffCredentials()
            val target = app.targetRepo.get() ?: DailyTarget.SCREENSHOT_DEFAULT
            _state.update {
                it.copy(
                    serverUrl = srv?.baseUrl ?: defaultServerUrl(),
                    serverUser = srv?.user ?: "",
                    serverPass = srv?.password ?: "",
                    offUser = off?.user ?: "",
                    offPass = off?.password ?: "",
                    targetCals = target.caloriesKcal.toString(),
                    targetProtein = target.proteinG.toString(),
                    targetFat = target.fatG.toString(),
                    targetCarbs = target.carbsG.toString(),
                )
            }
        }
    }

    private fun defaultServerUrl(): String = "http://10.0.2.2:8080"

    fun onServerUrl(v: String) = _state.update { it.copy(serverUrl = v) }
    fun onServerUser(v: String) = _state.update { it.copy(serverUser = v) }
    fun onServerPass(v: String) = _state.update { it.copy(serverPass = v) }
    fun onOffUser(v: String) = _state.update { it.copy(offUser = v) }
    fun onOffPass(v: String) = _state.update { it.copy(offPass = v) }
    fun onCals(v: String) = _state.update { it.copy(targetCals = v.filter(Char::isDigit)) }
    fun onProtein(v: String) = _state.update { it.copy(targetProtein = v.filter(Char::isDigit)) }
    fun onFat(v: String) = _state.update { it.copy(targetFat = v.filter(Char::isDigit)) }
    fun onCarbs(v: String) = _state.update { it.copy(targetCarbs = v.filter(Char::isDigit)) }

    fun save() {
        val s = _state.value
        app.settings.setServerCredentials(ServerCredentials(s.serverUrl.trim(), s.serverUser.trim(), s.serverPass))
        app.settings.setOffCredentials(OffCredentials(s.offUser.trim(), s.offPass))
        scope.launch {
            app.targetRepo.upsert(DailyTarget(
                caloriesKcal = s.targetCals.toIntOrNull() ?: 0,
                proteinG = s.targetProtein.toIntOrNull() ?: 0,
                fatG = s.targetFat.toIntOrNull() ?: 0,
                carbsG = s.targetCarbs.toIntOrNull() ?: 0,
                updatedAt = 0L,
            ))
        }
    }

    fun testServer() {
        scope.launch {
            save()
            val api = app.macrosApi()
            val ok = runCatching { api?.authCheck() ?: false }.getOrDefault(false)
            _state.update { it.copy(testServerResult = if (ok) "Server: ok" else "Server: failed") }
        }
    }

    fun syncNow() {
        scope.launch {
            save()
            val sync = app.syncOrchestrator()
            val result = runCatching { sync?.syncNow() }.getOrNull()
            val banner = when {
                sync == null -> "Configure server first"
                result == null -> "Sync error"
                result.toString().startsWith("Ok") -> "Sync ok"
                else -> "Sync error"
            }
            _state.update { it.copy(syncBanner = banner) }
            app.settings.setLastSync(app.now.now())
        }
    }
}
