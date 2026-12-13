package io.github.patrikstar.plaza.core.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Base class for every screen's state holder (ADR-005): one immutable [State], user actions as [Intent],
 * one-off UI [Effect]s (snackbar, haptics, share sheet). Navigation is NOT an effect — it goes through `Navigator`.
 *
 * Built on the multiplatform `androidx.lifecycle.ViewModel`:
 * - Android / iOS-Compose: owned by a `ViewModelStoreOwner` (Activity, navigation entry), survives config changes;
 * - iOS-SwiftUI: owned by a Swift wrapper that clears it when the screen goes away (step 7.5).
 * When cleared, [viewModelScope] is cancelled and all work started from it stops.
 *
 * Swift note: generic parameters of a Kotlin class are exported to Objective-C, but members typed with them may
 * show up less precisely in Swift. Concrete ViewModels can re-expose typed properties if needed (ADR-005, to verify).
 */
public abstract class MviViewModel<State : Any, Intent : Any, Effect : Any>(
    initialState: State,
) : ViewModel() {

    private val mutableState = MutableStateFlow(initialState)

    /** The single source of truth for the UI. Always has a value; equal values are not re-emitted. */
    public val state: StateFlow<State> = mutableState.asStateFlow()

    /**
     * A Channel (not a SharedFlow): an effect sent while nobody collects — e.g. during rotation, or before the
     * SwiftUI `.task {}` started — is kept in the buffer and delivered to the next collector exactly once.
     * A SharedFlow with no subscribers would drop it. Trade-off: only ONE collector may consume effects.
     */
    private val effectChannel = Channel<Effect>(Channel.BUFFERED)

    /** One-off effects. Collect from exactly one place per screen. */
    public val effects: Flow<Effect> = effectChannel.receiveAsFlow()

    /** The only entry point for user actions. Implement with an exhaustive `when (intent)`. */
    public abstract fun onIntent(intent: Intent)

    /** Current state, for reading inside [onIntent] handlers. */
    protected val currentState: State
        get() = mutableState.value

    /**
     * Atomically replaces the state: `reduce { copy(isLoading = true) }`.
     * `update` retries on concurrent modification, so two coroutines reducing at once never lose an update.
     */
    protected fun reduce(transform: State.() -> State) {
        mutableState.update(transform)
    }

    /** Sends a one-off effect. Suspends (inside [viewModelScope]) only if the buffer is full; never drops. */
    protected fun emit(effect: Effect) {
        viewModelScope.launch { effectChannel.send(effect) }
    }

    /**
     * Collects this flow for the ViewModel's lifetime. A failure goes to [onError] instead of crashing the app
     * (an uncaught exception in [viewModelScope] would); cancellation is never swallowed.
     */
    protected fun <T> Flow<T>.collectInViewModelScope(
        onError: (Throwable) -> Unit,
        onValue: (T) -> Unit,
    ): Job = onEach { value -> onValue(value) }
        .catch { error ->
            if (error is CancellationException) throw error
            onError(error)
        }
        .launchIn(viewModelScope)
}
