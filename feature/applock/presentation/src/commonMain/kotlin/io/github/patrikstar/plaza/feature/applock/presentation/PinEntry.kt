package io.github.patrikstar.plaza.feature.applock.presentation

import io.github.patrikstar.plaza.feature.applock.domain.LockProtection

/** What a PIN pad shows. The digits themselves stay in the ViewModel: UI state is compared, logged and previewed. */
public data class PinEntry(
    val enteredDigits: Int = 0,
    val length: Int = LockProtection.PIN_LENGTH,
    val error: PinError? = null,
)

/** Shown until the next digit. */
public sealed interface PinError {
    public data class Wrong(val attemptsLeft: Int) : PinError

    /** The new PIN was repeated differently. */
    public data object Mismatch : PinError
}

/** The digits typed so far. */
internal class PinDigits {
    var value: String = ""
        private set

    val isFull: Boolean get() = value.length == LockProtection.PIN_LENGTH

    fun add(digit: Int) {
        require(digit in 0..9) { "$digit is not a digit" }
        if (!isFull) value += digit
    }

    fun removeLast() {
        value = value.dropLast(1)
    }

    /** Returns what was typed and starts over. */
    fun take(): String = value.also { value = "" }
}
