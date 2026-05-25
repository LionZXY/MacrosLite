package uk.kulikov.macroslite.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uk.kulikov.macroslite.AppContainer
import uk.kulikov.macroslite.domain.sync.SyncResult

class SyncController(
    private val app: AppContainer,
    private val scope: CoroutineScope,
) {
    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status.asStateFlow()

    private val triggers = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val triggerFlow = triggers.asSharedFlow()

    init { scope.launch { runFromForeground() } }

    fun requestSync() { triggers.tryEmit(Unit) }

    private var debounce: Job? = null
    fun mutationHappened() {
        debounce?.cancel()
        debounce = scope.launch {
            delay(500)
            sync()
        }
    }

    private suspend fun runFromForeground() {
        sync()
        triggers.collect { sync() }
    }

    private suspend fun sync() {
        val sync = app.syncOrchestrator() ?: run {
            _status.value = "Sync: configure server"; return
        }
        var attempt = 0
        var delayMs = 1_000L
        while (attempt < 4) {
            val r = sync.syncNow()
            if (r is SyncResult.Ok) {
                app.settings.setLastSync(app.now.now())
                _status.value = "Synced (${r.pulledRows} in, ${r.pushedRows} out)"
                return
            }
            delay(delayMs); delayMs *= 2; attempt++
        }
        _status.value = "Sync failed"
    }
}
