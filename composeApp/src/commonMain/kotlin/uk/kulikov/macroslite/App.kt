package uk.kulikov.macroslite

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import uk.kulikov.macroslite.core.SyncController
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.nav.MacrosNavGraph

val LocalSyncController = staticCompositionLocalOf<SyncController> { error("SyncController not provided") }

@Composable
fun App(container: AppContainer) {
    val scope = rememberCoroutineScope()
    val sync = remember(container) { SyncController(container, scope) }
    val syncStatus by sync.status.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(container) { container.targetRepo.seedIfMissing(DailyTarget.SCREENSHOT_DEFAULT) }
    LaunchedEffect(syncStatus) { syncStatus?.let { snackbar.showSnackbar(it) } }

    CompositionLocalProvider(LocalAppContainer provides container, LocalSyncController provides sync) {
        MaterialTheme {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.fillMaxSize()) {
                    MacrosNavGraph(
                        initialIsoDate = kotlinx.datetime.Clock.System.todayIn(TimeZone.currentSystemDefault()).toString(),
                    )
                    SnackbarHost(snackbar)
                }
            }
        }
    }
}
