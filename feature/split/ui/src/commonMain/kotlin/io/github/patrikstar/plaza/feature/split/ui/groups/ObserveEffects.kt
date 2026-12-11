package io.github.patrikstar.plaza.feature.split.ui.groups

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Collects one-off effects while the screen is at least STARTED (ADR-005).
 *
 * - `repeatOnLifecycle(STARTED)`: no snackbar is shown into a backgrounded screen; effects sent meanwhile wait in the
 *   ViewModel's Channel and are delivered on return (nothing is lost, nothing is replayed).
 * - `Dispatchers.Main.immediate`: an effect emitted right before a configuration change is handled in the same frame
 *   instead of being dispatched after the collector is already cancelled.
 * - `rememberUpdatedState`: the latest `onEffect` lambda is used without restarting collection on recomposition.
 *
 * Lives here while Split is the only feature; moves to a shared Compose helper module with the second feature.
 */
@Composable
internal fun <T> ObserveEffects(effects: Flow<T>, onEffect: suspend (T) -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnEffect by rememberUpdatedState(onEffect)
    LaunchedEffect(effects, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            withContext(Dispatchers.Main.immediate) {
                effects.collect { currentOnEffect(it) }
            }
        }
    }
}
