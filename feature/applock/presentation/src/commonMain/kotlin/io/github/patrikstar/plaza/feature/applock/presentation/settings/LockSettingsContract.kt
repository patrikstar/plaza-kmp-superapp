package io.github.patrikstar.plaza.feature.applock.presentation.settings

public data class LockSettingsUiState(
    val isLockOn: Boolean = false,
    val isBiometricsOn: Boolean = false,
)

public sealed interface LockSettingsIntent {
    /** Turning it on creates a PIN, turning it off asks for it. */
    public data object LockToggled : LockSettingsIntent

    public data object ChangePinClicked : LockSettingsIntent

    public data object BiometricsToggled : LockSettingsIntent

    public data object BackClicked : LockSettingsIntent
}

public sealed interface LockSettingsEffect
