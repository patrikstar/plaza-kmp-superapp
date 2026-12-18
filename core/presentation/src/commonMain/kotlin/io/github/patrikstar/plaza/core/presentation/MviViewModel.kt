package io.github.patrikstar.plaza.core.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import kotlin.reflect.KClass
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

/**
 * Base class for every screen's state holder (ADR-005): one immutable [State], user actions as [Intent],
 * one-off UI [Effect]s (snackbar, haptics, share sheet). Navigation is NOT an effect — it goes through `Navigator`.
 * Besides its own state, every screen has an [overlays] layer: blocking loading and dialogs (ADR-017).
 * A screen that loads its content uses [observeScreenContent]: a failed load or a missing subject is a blocking
 * dialog over the skeleton, not a state of the screen.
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

    /**
     * The user pressed [action] in a blocking dialog ([ScreenDialog.LoadFailed], [ScreenDialog.NotFound]).
     * Called by the UI, not by subclasses. Retry reloads the content of [observeScreenContent]; Back closes the
     * dialog and runs that call's `onBack`. Ignored if [dialog] isn't open any more (a double tap).
     */
    public fun onDialogAction(dialog: ScreenDialog, action: ScreenDialogAction) {
        if (dialog !in overlays.value.dialogs) return
        onDialogDismissed(dialog)
        val load = contentLoad ?: return
        when (action) {
            ScreenDialogAction.Retry -> start(load)
            ScreenDialogAction.Back -> load.onBack?.invoke()
        }
    }

    /**
     * The user pressed Retry on a root screen's inline [ContentError]. Called by the UI, not by subclasses.
     * Clears the error (the screen shows its skeleton again) and collects the content flow again.
     */
    public fun onContentRetry() {
        val load = contentLoad ?: return
        if (overlays.value.contentError == null) return
        mutableOverlays.update { it.copy(contentError = null) }
        start(load)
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
        showError(AppError.from(error))
    }

    /** A failed [io.github.patrikstar.plaza.core.common.outcome.Outcome]: `outcome.onError(::showError)`. */
    protected fun showError(error: AppError) {
        val isNoConnection = error.code == ClientErrorCodes.NO_CONNECTION
        showDialog(if (isNoConnection) ScreenDialog.NoInternet else ScreenDialog.GeneralError)
    }

    /**
     * The subject of the screen doesn't exist: opens the blocking [ScreenDialog.NotFound]. Its Back runs the
     * `onBack` of [observeScreenContent], so call this from that call's `onValue`.
     */
    protected fun showNotFound() {
        showDialog(ScreenDialog.NotFound)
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
     * Loads the screen's own content (ADR-017): collects this flow for the ViewModel's lifetime and passes each
     * value to [onValue]. One per screen; a second call replaces the first.
     * - If the flow fails, the blocking [ScreenDialog.LoadFailed] opens and the state stays as it is (the skeleton
     *   on first load). Retry closes the dialog and collects the flow again; Back closes it and calls [onBack].
     * - [onBack] leaves the screen — usually `{ navigator.back() }`. It is passed here, not overridden, so the base
     *   class stays free of navigation and a screen can't forget it. `null` on a root screen (nothing to go back
     *   to): a failure is then [ScreenOverlays.contentError], shown inline with Retry ([onContentRetry]), and
     *   system Back keeps working (ADR-017 Amendment 2).
     * - A missing subject (the flow emits null) is reported from [onValue] with [showNotFound].
     */
    protected fun <T> Flow<T>.observeScreenContent(
        onBack: (() -> Unit)?,
        onValue: (T) -> Unit,
    ) {
        contentLoad?.job?.cancel()
        val load = ContentLoad(flow = this, onBack = onBack, onValue = onValue)
        contentLoad = load
        start(load)
    }

    private var contentLoad: ContentLoad<*>? = null

    private class ContentLoad<T>(
        val flow: Flow<T>,
        val onBack: (() -> Unit)?,
        val onValue: (T) -> Unit,
    ) {
        var job: Job? = null

        /** Failures in a row; reset by a value. */
        var failures = 0
    }

    private fun <T> start(load: ContentLoad<T>) {
        load.job?.cancel()
        load.job = load.flow.collectInViewModelScope(
            onError = { error ->
                load.failures++
                val code = AppError.from(error).code
                if (load.onBack == null) {
                    mutableOverlays.update { it.copy(contentError = ContentError(code, attempt = load.failures)) }
                } else {
                    showDialog(ScreenDialog.LoadFailed(code, canGoBack = true, attempt = load.failures))
                }
            },
            onValue = { value ->
                load.failures = 0
                mutableOverlays.update { it.copy(contentError = null) }
                load.onValue(value)
            },
        )
    }

    /**
     * Collects this flow for the ViewModel's lifetime. A failure of the flow goes to [onError] instead of crashing
     * the app (an uncaught exception in [viewModelScope] would); cancellation is never swallowed.
     * Only the flow's own failures are caught: an exception thrown by [onValue] is a bug in the screen and is not
     * turned into an error dialog (`catch` sits before `onEach`, so it doesn't see it).
     */
    protected fun <T> Flow<T>.collectInViewModelScope(
        onError: (Throwable) -> Unit,
        onValue: (T) -> Unit,
    ): Job = this
        .catch { error ->
            if (error is CancellationException) throw error
            onError(error)
        }
        .onEach { value -> onValue(value) }
        .launchIn(viewModelScope)
}
