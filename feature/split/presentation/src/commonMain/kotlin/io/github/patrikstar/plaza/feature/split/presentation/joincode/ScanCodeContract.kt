package io.github.patrikstar.plaza.feature.split.presentation.joincode

/** @property isForeignCode the camera sees a QR code that doesn't lead to a group. */
public data class ScanCodeUiState(val isForeignCode: Boolean = false)

public sealed interface ScanCodeIntent {
    public data object BackClicked : ScanCodeIntent

    /** Comes many times a second while the camera sees a code. */
    public data class CodeScanned(val text: String) : ScanCodeIntent
}

public sealed interface ScanCodeEffect
