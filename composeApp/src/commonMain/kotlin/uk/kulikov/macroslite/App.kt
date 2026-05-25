package uk.kulikov.macroslite

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.nav.MacrosNavGraph

@Composable
fun App(container: AppContainer) {
    LaunchedEffect(container) {
        container.targetRepo.seedIfMissing(DailyTarget.SCREENSHOT_DEFAULT)
    }
    CompositionLocalProvider(LocalAppContainer provides container) {
        MaterialTheme {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.fillMaxSize()) {
                    MacrosNavGraph(initialIsoDate = kotlinx.datetime.Clock.System.todayIn(TimeZone.currentSystemDefault()).toString())
                }
            }
        }
    }
}
