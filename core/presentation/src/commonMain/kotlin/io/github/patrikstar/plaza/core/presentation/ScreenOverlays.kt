package io.github.patrikstar.plaza.core.presentation

import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes

/**
 * What covers a screen besides its own `UiState` (ADR-017).
 *
 * @property loadingCount running [MviViewModel.launchWithLoading] jobs; the indicator stays while any of them is.
 * @property dialogs oldest first; the UI shows the last one.
 * @property isRefreshing the user has pulled to refresh ([MviViewModel.onRefresh]) and the answer isn't here yet.
 * @property refreshError why the last pull brought nothing; what the screen shows is still what it had before.
 */
public data class ScreenOverlays(
    val loadingCount: Int = 0,
    val dialogs: List<ScreenDialog> = emptyList(),
    val contentError: ContentError? = null,
    val isRefreshing: Boolean = false,
    val refreshError: RefreshError? = null,
) {
    /** Swift has no default arguments: keeps `ScreenOverlays(loadingCount:dialogs:)` working there. */
    public constructor(loadingCount: Int, dialogs: List<ScreenDialog>) :
        this(loadingCount, dialogs, contentError = null)

    public val isLoading: Boolean get() = loadingCount > 0

    public val dialog: ScreenDialog? get() = dialogs.lastOrNull()

    public companion object {
        public val None: ScreenOverlays = ScreenOverlays()
    }
}

/** A dialog over a screen. Features add their own through [FeatureDialog]. */
public sealed interface ScreenDialog {
    public data object GeneralError : ScreenDialog

    public data object NoInternet : ScreenDialog

    /**
     * Blocking: only Retry and Back close it. [canGoBack] is always true now (a root screen gets [ContentError]);
     * it stays until the SwiftUI client catches up. [attempt] makes a retry that fails at once a new, unequal value,
     * so SwiftUI, which hid the alert on tap, shows it again.
     */
    public data class LoadFailed(val code: String, val canGoBack: Boolean, val attempt: Int = 1) : ScreenDialog {
        public val isNoConnection: Boolean get() = code == ClientErrorCodes.NO_CONNECTION
    }

    /** The screen's subject was deleted elsewhere or the link is stale. Blocking, Back only. */
    public data object NotFound : ScreenDialog

    /** Carries data, not text: the UI localizes. At most one dialog of each class is open at a time. */
    public interface FeatureDialog : ScreenDialog
}

/**
 * A root screen's failed load, shown inline (ADR-017 Amendment 2): a blocking dialog there would swallow system
 * Back, and the app couldn't be left.
 */
public data class ContentError(val code: String, val attempt: Int = 1) {
    public val isNoConnection: Boolean get() = code == ClientErrorCodes.NO_CONNECTION
}

/** A pull to refresh failed (ADR-017 Amendment 6). A short message, not a dialog: the content is still there to read. */
public data class RefreshError(val code: String) {
    public val isNoConnection: Boolean get() = code == ClientErrorCodes.NO_CONNECTION
}

public enum class ScreenDialogAction {
    Retry,
    Back,
}
