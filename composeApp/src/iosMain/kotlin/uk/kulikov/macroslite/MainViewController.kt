package uk.kulikov.macroslite

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController

fun MainViewController() = ComposeUIViewController {
    val container = remember { IosAppContainer() }
    App(container)
}
