package io.github.patrikstar.plaza.feature.settings.presentation.navigation

import kotlinx.coroutines.flow.Flow

/** Whether a PIN protects the app. The app lock keeps it, and the app graph knows it (ADR-004). */
public fun interface AppLockState {
    public fun observeIsOn(): Flow<Boolean>
}
