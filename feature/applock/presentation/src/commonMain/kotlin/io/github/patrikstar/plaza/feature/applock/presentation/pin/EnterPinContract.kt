package io.github.patrikstar.plaza.feature.applock.presentation.pin

import io.github.patrikstar.plaza.feature.applock.presentation.PinEntry

public data class EnterPinUiState(
    val step: PinStep,
    val pin: PinEntry = PinEntry(),
)

public enum class PinStep {
    /** The PIN the app has now. */
    Current,
    New,
    Repeat,

    /** The first PIN is set; the device could make it faster. */
    OfferBiometrics,
}

public sealed interface EnterPinIntent {
    /** The UI knows whether the device has biometrics set up. */
    public data class BiometricsChecked(val isAvailable: Boolean) : EnterPinIntent

    public data class DigitClicked(val digit: Int) : EnterPinIntent

    public data object BackspaceClicked : EnterPinIntent

    public data object BiometricsAccepted : EnterPinIntent

    public data object BiometricsDeclined : EnterPinIntent

    public data object BackClicked : EnterPinIntent
}

public sealed interface EnterPinEffect
