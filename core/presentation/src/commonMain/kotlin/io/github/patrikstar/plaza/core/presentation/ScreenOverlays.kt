package io.github.patrikstar.plaza.core.presentation

import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes

/**
 * What covers a screen besides its own content (ADR-017): a blocking loading indicator, dialogs, and the inline
 * error of a root screen whose content failed to load.
 * Lives next to `UiState` in every [MviViewModel], so screens don't each re-declare "isLoading / error" fields
 * for the common cases. Screen-specific loading (skeletons) stays in the screen's own `UiState`.
 *
 * @property loadingCount how many [MviViewModel.launchWithLoading] jobs (or [MviViewModel.showLoading] calls) are
 *   running; the indicator stays while any of them is.
 * @property dialogs open dialogs, oldest first; the UI shows the last one.
 * @property contentError the content of a root screen couldn't be loaded (ADR-017 Amendment 2): the screen shows
 *   it in place of its content, with Retry ([MviViewModel.onContentRetry]). Null while loading or loaded.
 */
public data class ScreenOverlays(
    val loadingCount: Int = 0,
    val dialogs: List<ScreenDialog> = emptyList(),
    val contentError: ContentError? = null,
) {
    /** Swift has no default arguments: keeps `ScreenOverlays(loadingCount:dialogs:)` working there. */
    public constructor(loadingCount: Int, dialogs: List<ScreenDialog>) : this(loadingCount, dialogs, null)

    public val isLoading: Boolean get() = loadingCount > 0

    /** The dialog to show now, or null. */
    public val dialog: ScreenDialog? get() = dialogs.lastOrNull()

    public companion object {
        public val None: ScreenOverlays = ScreenOverlays()
    }
}

/**
 * A dialog over a screen. The common ones are defined here and rendered by the shared UI helpers
 * (Compose `ScreenOverlays`, SwiftUI `.plazaOverlays`); a feature adds its own by implementing [FeatureDialog]
 * and renders them in the slot those helpers provide.
 */
public sealed interface ScreenDialog {
    /** Anything unexpected: "Something went wrong". */
    public data object GeneralError : ScreenDialog

    /** `client.network.no_connection` (ADR-009). */
    public data object NoInternet : ScreenDialog

    /**
     * The screen's content couldn't be loaded (ADR-017): the screen has nothing to show. Blocking — no tap outside,
     * no system back; the actions are [ScreenDialogAction.Retry] and [ScreenDialogAction.Back]. A root screen gets
     * [ContentError] instead (Amendment 2), so [canGoBack] is true for every dialog the base class opens now; it
     * stays until the SwiftUI client catches up.
     * [code] (ADR-009) picks the message: no connection or the general one.
     * [attempt] counts failures in a row (1, 2, …): a retry that fails at once gives a new, unequal dialog, so a UI
     * that hid the alert on tap (SwiftUI) sees a change and shows it again.
     */
    public data class LoadFailed(val code: String, val canGoBack: Boolean, val attempt: Int = 1) : ScreenDialog {
        public val isNoConnection: Boolean get() = code == ClientErrorCodes.NO_CONNECTION
    }

    /**
     * What the screen shows doesn't exist (deleted on another device, stale link). Blocking like [LoadFailed],
     * with [ScreenDialogAction.Back] only.
     */
    public data object NotFound : ScreenDialog

    /**
     * A feature-specific dialog, e.g. `data class ConfirmDelete(val groupName: String) : ScreenDialog.FeatureDialog`.
     * Carries data, not text (the UI localizes). At most one dialog of each class is open at a time.
     */
    public interface FeatureDialog : ScreenDialog
}

/**
 * The content of a root screen couldn't be loaded (ADR-017 Amendment 2). Not a dialog: a root screen has nothing to
 * go back to, and a blocking dialog there would swallow system Back (the app couldn't be left with Back).
 * [code] (ADR-009) picks the message; [attempt] counts failures in a row, like [ScreenDialog.LoadFailed.attempt].
 */
public data class ContentError(val code: String, val attempt: Int = 1) {
    public val isNoConnection: Boolean get() = code == ClientErrorCodes.NO_CONNECTION
}

/** A button of a blocking dialog ([ScreenDialog.LoadFailed], [ScreenDialog.NotFound]); see `onDialogAction`. */
public enum class ScreenDialogAction {
    /** Load the screen's content again. */
    Retry,

    /** Leave the screen. */
    Back,
}
