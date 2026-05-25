package uk.kulikov.macroslite

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() {
    val container = DesktopAppContainer()
    application {
        Window(onCloseRequest = ::exitApplication, title = "Macros Lite") {
            App(container)
        }
    }
}
