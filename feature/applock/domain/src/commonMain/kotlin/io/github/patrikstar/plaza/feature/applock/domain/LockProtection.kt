package io.github.patrikstar.plaza.feature.applock.domain

/**
 * How the app is protected. Without a PIN there is no lock, and inactivity ends the session instead.
 *
 * @property attemptsLeft how many wrong PINs are still allowed, [MAX_ATTEMPTS] after a right one.
 */
public data class LockProtection(
    val hasPin: Boolean = false,
    val isBiometricsOn: Boolean = false,
    val attemptsLeft: Int = MAX_ATTEMPTS,
) {
    public companion object {
        public const val PIN_LENGTH: Int = 4
        public const val MAX_ATTEMPTS: Int = 5
    }
}

public sealed interface PinCheck {
    public data object Accepted : PinCheck

    public data class Wrong(val attemptsLeft: Int) : PinCheck

    /** The PIN is worth nothing any more: only a full sign-in helps. */
    public data object NoAttemptsLeft : PinCheck
}
