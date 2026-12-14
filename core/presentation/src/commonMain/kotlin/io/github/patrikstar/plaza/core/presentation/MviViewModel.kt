package io.github.patrikstar.plaza.core.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CodedError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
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
import kotlin.reflect.KClass

/**
 * Base class for every screen's state holder (ADR-005): one immutable [State], user actions as [Intent],
 * one-off UI [Effect]s (snackbar, haptics, share sheet). Navigation is NOT an effect — it goes through `Navigator`.
 * Besides its own state, every screen has an [overlays] layer: blocking loading and dialogs (ADR-017).
 *
 * Built on the multiplatform `androidx.lifecycle.ViewModel`:
 * - Android / iOS-Compose: owned by a `ViewModelStoreOwner` (Activity, navigation entry), survives config changes;
 * - iOS-SwiftUI: owned by a Swift wrapper that clears it when the screen goes away.
 * When cleared, [viewModelScope] is cancelled and all work started from it stops.
 */
public abstract class MviViewModel<State : Any, Intent : Any, Effect : Any>(
    initialState: State,
) : ViewModel() {

    private val mutableState = MutableStateFlow(initialState)

    /** The single source of truth for the UI. Always has a value; equal values are not re-emitted. */
    public val state: StateFlow<State> = mutableState.asStateFlow()

    /**
     * A Channel (not a SharedFlow): an effect sent while nobody collects — e.g. during rotation, or before the
     * SwiftUI `.task {}` started — is kept and delivered to the next collector exactly once.
     * A SharedFlow with no subscribers would drop it. Trade-off: only ONE collector may consume effects.
     * UNLIMITED: [emit] never suspends and never drops; effects are rare, so the buffer stays tiny.
     */
    private val effectChannel = Channel<Effect>(Channel.UNLIMITED)

    /** One-off effects. Collect from exactly one place per screen. */
    public val effects: Flow<Effect> = effectChannel.receiveAsFlow()

    private val mutableOverlays = MutableStateFlow(ScreenOverlays.None)

    /** Blocking loading and dialogs over the screen. Rendered by `ScreenOverlays` (Compose) / `.plazaOverlays` (SwiftUI). */
    public val overlays: StateFlow<ScreenOverlays> = mutableOverlays.asStateFlow()

    /** The only entry point for user actions. Implement with an exhaustive `when (intent)`. */
    public abstract fun onIntent(intent: Intent)

    /** The user closed [dialog] (OK button, tap outside, back). Called by the UI, not by subclasses. */
    public fun onDialogDismissed(dialog: ScreenDialog) {
        mutableOverlays.update { overlays -> overlays.copy(dialogs = overlays.dialogs - dialog) }
    }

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

    /** Sends a one-off effect, in order, without suspending. */
    protected fun emit(effect: Effect) {
        effectChannel.trySend(effect)
    }

    /**
     * Runs [block] in [viewModelScope] behind the blocking loading indicator.
     * - The indicator is removed in `finally`: it never sticks, whether [block] succeeds, fails or is cancelled.
     * - A failure becomes a dialog ([showError]); cancellation is rethrown, never shown.
     *
     * For loading that keeps the screen usable (skeletons, pull-to-refresh) use the screen's own `UiState` instead.
     */
    protected fun launchWithLoading(block: suspend CoroutineScope.() -> Unit): Job = viewModelScope.launch {
        showLoading()
        try {
            block()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            showError(error)
        } finally {
            hideLoading()
        }
    }

    protected fun showLoading() {
        mutableOverlays.update { it.copy(loadingCount = it.loadingCount + 1) }
    }

    protected fun hideLoading() {
        mutableOverlays.update { it.copy(loadingCount = (it.loadingCount - 1).coerceAtLeast(0)) }
    }

    /** Opens [dialog] on top. An open dialog of the same class is replaced, so repeated errors don't pile up. */
    protected fun showDialog(dialog: ScreenDialog) {
        mutableOverlays.update { overlays ->
            overlays.copy(dialogs = overlays.dialogs.filterNot { it::class == dialog::class } + dialog)
        }
    }

    protected fun showGeneralError() {
        showDialog(ScreenDialog.GeneralError)
    }

    protected fun showNoInternet() {
        showDialog(ScreenDialog.NoInternet)
    }

    /** Maps an error to a dialog by its ADR-009 code; anything without a known code is a general error. */
    protected fun showError(error: Throwable) {
        val code = (error as? CodedError)?.code
        showDialog(if (code == ClientErrorCodes.NO_CONNECTION) ScreenDialog.NoInternet else ScreenDialog.GeneralError)
    }

    /** Closes every open dialog of [type] (and its subtypes). */
    protected fun dismiss(type: KClass<out ScreenDialog>) {
        mutableOverlays.update { overlays -> overlays.copy(dialogs = overlays.dialogs.filterNot(type::isInstance)) }
    }

    /** `dismiss<ConfirmDelete>()`. */
    protected inline fun <reified T : ScreenDialog> dismiss() {
        dismiss(T::class)
    }

    /** Closes every dialog. A running [launchWithLoading] keeps its loading indicator until it finishes. */
    protected fun dismissAll() {
        mutableOverlays.update { it.copy(dialogs = emptyList()) }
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
