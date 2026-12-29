package io.github.patrikstar.plaza.core.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onError
import kotlin.reflect.KClass
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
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

    /**
     * The user has pulled to refresh (ADR-017 Amendment 6): runs [refreshContent] and tells about it in [overlays]. Another
     * pull meanwhile does nothing.
     */
    public fun onRefresh() {
        val current = overlays.value
        if (current.isRefreshing) return
        // There is nothing to refresh yet: the first load is what has to be repeated.
        if (current.contentError != null) return onContentRetry()
        mutableOverlays.update { it.copy(isRefreshing = true, refreshError = null) }
        viewModelScope.launch {
            try {
                val shown = launch { delay(MIN_REFRESH_SHOWN) }
                val outcome = refreshContent()
                shown.join()
                outcome.onError { error -> mutableOverlays.update { it.copy(refreshError = RefreshError(error.code)) } }
            } finally {
                mutableOverlays.update { it.copy(isRefreshing = false) }
            }
        }
    }

    /** The message about [error] was shown. */
    public fun onRefreshErrorShown(error: RefreshError) {
        mutableOverlays.update { if (it.refreshError == error) it.copy(refreshError = null) else it }
    }

    /**
     * Asks the server for what this screen shows. What is new comes the usual way, through the flow of
     * [observeScreenContent]. A screen with pull to refresh overrides it.
     */
    protected open suspend fun refreshContent(): Outcome<Unit> = error("This screen has no pull to refresh")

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

    private fun showLoading() {
        mutableOverlays.update { it.copy(loadingCount = it.loadingCount + 1) }
    }

    private fun hideLoading() {
        mutableOverlays.update { it.copy(loadingCount = (it.loadingCount - 1).coerceAtLeast(0)) }
    }

    /** An open dialog of the same class is replaced, so repeated errors don't pile up. */
    protected fun showDialog(dialog: ScreenDialog) {
        mutableOverlays.update { overlays ->
            overlays.copy(dialogs = overlays.dialogs.filterNot { it::class == dialog::class } + dialog)
        }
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
    private fun <T> Flow<T>.collectInViewModelScope(
        onError: (Throwable) -> Unit,
        onValue: (T) -> Unit,
    ): Job = this
        .catch { error ->
            if (error is CancellationException) throw error
            onError(error)
        }
        .onEach { value -> onValue(value) }
        .launchIn(viewModelScope)

    private companion object {
        /** An answer can come within a frame: a spinner that only flashes looks like nothing has happened. */
        val MIN_REFRESH_SHOWN: Duration = 500.milliseconds
    }
}
