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
 * Base class for every screen's state holder (ADR-005, ADR-017): [State], [Intent], one-off [Effect]s and the
 * [overlays] layer. Navigation is not an effect: it goes through `Navigator`.
 */
public abstract class MviViewModel<State : Any, Intent : Any, Effect : Any>(
    initialState: State,
) : ViewModel() {

    private val mutableState = MutableStateFlow(initialState)

    public val state: StateFlow<State> = mutableState.asStateFlow()

    // A Channel, not a SharedFlow: an effect sent while nobody collects (rotation) waits for the next collector
    // instead of being dropped. The price: only one collector.
    private val effectChannel = Channel<Effect>(Channel.UNLIMITED)

    /** One-off effects. Collect from exactly one place per screen. */
    public val effects: Flow<Effect> = effectChannel.receiveAsFlow()

    private val mutableOverlays = MutableStateFlow(ScreenOverlays.None)

    public val overlays: StateFlow<ScreenOverlays> = mutableOverlays.asStateFlow()

    public abstract fun onIntent(intent: Intent)

    public fun onDialogDismissed(dialog: ScreenDialog) {
        mutableOverlays.update { overlays -> overlays.copy(dialogs = overlays.dialogs - dialog) }
    }

    public fun onDialogAction(dialog: ScreenDialog, action: ScreenDialogAction) {
        val isAlreadyClosed = dialog !in overlays.value.dialogs // a double tap
        if (isAlreadyClosed) return
        onDialogDismissed(dialog)
        val load = contentLoad ?: return
        when (action) {
            ScreenDialogAction.Retry -> startCollecting(load)
            ScreenDialogAction.Back -> load.onBack?.invoke()
        }
    }

    public fun onContentRetry() {
        val load = contentLoad ?: return
        if (overlays.value.contentError == null) return
        mutableOverlays.update { it.copy(contentError = null) }
        startCollecting(load)
    }

    protected val currentState: State
        get() = mutableState.value

    protected fun reduce(transform: State.() -> State) {
        mutableState.update(transform)
    }

    protected fun emit(effect: Effect) {
        effectChannel.trySend(effect)
    }

    /**
     * Runs [block] behind the blocking loading indicator; a failure becomes an error dialog. For loading that keeps
     * the screen usable (skeletons, pull-to-refresh) use the screen's own `UiState`.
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

    /** An open dialog of the same class is replaced, so repeated errors don't pile up. */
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

    protected fun showError(error: Throwable) {
        showError(AppError.from(error))
    }

    protected fun showError(error: AppError) {
        val isNoConnection = error.code == ClientErrorCodes.NO_CONNECTION
        showDialog(if (isNoConnection) ScreenDialog.NoInternet else ScreenDialog.GeneralError)
    }

    /** Call from the `onValue` of [observeScreenContent]: the dialog's Back runs that call's `onBack`. */
    protected fun showNotFound() {
        showDialog(ScreenDialog.NotFound)
    }

    protected fun dismiss(type: KClass<out ScreenDialog>) {
        mutableOverlays.update { overlays -> overlays.copy(dialogs = overlays.dialogs.filterNot(type::isInstance)) }
    }

    protected inline fun <reified T : ScreenDialog> dismiss() {
        dismiss(T::class)
    }

    /** A running [launchWithLoading] keeps its loading indicator until it finishes. */
    protected fun dismissAll() {
        mutableOverlays.update { it.copy(dialogs = emptyList()) }
    }

    /**
     * Loads the screen's own content (ADR-017); one per screen. A failure opens [ScreenDialog.LoadFailed] with
     * Retry / Back ([onBack], usually `{ navigator.back() }`). A root screen passes `onBack = null` and gets the
     * inline [ScreenOverlays.contentError] instead, so system Back still leaves the app (Amendment 2).
     */
    protected fun <T> Flow<T>.observeScreenContent(
        onBack: (() -> Unit)?,
        onValue: (T) -> Unit,
    ) {
        contentLoad?.job?.cancel()
        val load = ContentLoad(flow = this, onBack = onBack, onValue = onValue)
        contentLoad = load
        startCollecting(load)
    }

    private var contentLoad: ContentLoad<*>? = null

    private class ContentLoad<T>(
        val flow: Flow<T>,
        val onBack: (() -> Unit)?,
        val onValue: (T) -> Unit,
    ) {
        var job: Job? = null
        var consecutiveFailures = 0
        val isRootScreen: Boolean get() = onBack == null
    }

    private fun <T> startCollecting(load: ContentLoad<T>) {
        load.job?.cancel()
        load.job = load.flow.collectInViewModelScope(
            onError = { error ->
                load.consecutiveFailures++
                val code = AppError.from(error).code
                val attempt = load.consecutiveFailures
                if (load.isRootScreen) {
                    mutableOverlays.update { it.copy(contentError = ContentError(code, attempt)) }
                } else {
                    showDialog(ScreenDialog.LoadFailed(code, canGoBack = true, attempt = attempt))
                }
            },
            onValue = { value ->
                load.consecutiveFailures = 0
                mutableOverlays.update { it.copy(contentError = null) }
                load.onValue(value)
            },
        )
    }

    /**
     * A failure of the flow goes to [onError] instead of crashing the app. An exception thrown by [onValue] is a bug
     * in the screen and still crashes: `catch` sits before `onEach`, so it doesn't see it.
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
