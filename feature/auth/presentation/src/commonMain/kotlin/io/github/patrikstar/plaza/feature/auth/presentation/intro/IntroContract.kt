package io.github.patrikstar.plaza.feature.auth.presentation.intro

import io.github.patrikstar.plaza.core.presentation.ScreenDialog

/** Nothing on the intro changes. */
public data object IntroUiState

public sealed interface IntroIntent {
    public data object LogInClicked : IntroIntent
    public data object SignUpClicked : IntroIntent

    /** Asks first when that would erase someone's data: opens [IntroDialog.ConfirmDemo]. */
    public data object DemoClicked : IntroIntent

    /** The confirm button of [IntroDialog.ConfirmDemo]; closes the dialog. */
    public data object DemoConfirmed : IntroIntent
    public data object SettingsClicked : IntroIntent
}

public sealed interface IntroDialog : ScreenDialog.FeatureDialog {
    /** The data of someone whose session has ended is still on the device; the demo needs its place. */
    public data object ConfirmDemo : IntroDialog
}

public sealed interface IntroEffect
