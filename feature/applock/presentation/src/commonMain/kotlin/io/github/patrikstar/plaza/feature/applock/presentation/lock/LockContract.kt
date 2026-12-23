package io.github.patrikstar.plaza.feature.applock.presentation.lock

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.applock.presentation.PinEntry

/**
 * @property secondsLeft to answer "Are you still here?"; only while [LockStage.Asking].
 * @property hasPin what follows without an answer: the lock, or without a PIN the end of the session.
 */
public data class LockUiState(
    val stage: LockStage = LockStage.Open,
    val secondsLeft: Int = 0,
    val hasPin: Boolean = false,
    val isBiometricsOn: Boolean = false,
    val pin: PinEntry = PinEntry(),
)

public enum class LockStage {
    Open,

    /** The screens are visible, under a dialog. */
    Asking,
    Locked,

    /** The session is ending: neither the screens nor the PIN pad. */
    Closing,
}

public sealed interface LockIntent {
    /** Any touch or typing anywhere in the app. */
    public data object UserActed : LockIntent

    public data object AppShown : LockIntent

    public data object AppHidden : LockIntent

    /** "Yes, I'm here." */
    public data object StayClicked : LockIntent

    public data object LogOutClicked : LockIntent

    public data class DigitClicked(val digit: Int) : LockIntent

    public data object BackspaceClicked : LockIntent

    public data object BiometricsAccepted : LockIntent

    /** Asks first: opens [LockDialog.ConfirmForgotPin]. */
    public data object ForgotPinClicked : LockIntent

    public data object ForgotPinConfirmed : LockIntent
}

public sealed interface LockDialog : ScreenDialog.FeatureDialog {
    /** The way past a forgotten PIN is a full sign-in. */
    public data object ConfirmForgotPin : LockDialog
}

public sealed interface LockEffect
