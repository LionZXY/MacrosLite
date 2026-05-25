package uk.kulikov.macroslite

import androidx.compose.ui.window.ComposeUIViewController

fun MainViewController() = ComposeUIViewController { App(IosAppContainer()) }
