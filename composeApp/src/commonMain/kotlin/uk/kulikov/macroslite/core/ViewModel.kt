package uk.kulikov.macroslite.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

abstract class ViewModel {
    protected val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    open fun onCleared() { scope.cancel() }
}

@Composable
inline fun <reified VM : ViewModel> rememberViewModel(crossinline factory: () -> VM): VM {
    val vm = remember { factory() }
    DisposableEffect(vm) { onDispose { vm.onCleared() } }
    return vm
}
