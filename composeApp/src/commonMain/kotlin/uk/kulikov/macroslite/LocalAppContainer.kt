package uk.kulikov.macroslite

import androidx.compose.runtime.staticCompositionLocalOf

val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer not provided") }
