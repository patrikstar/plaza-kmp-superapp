package io.github.patrikstar.plaza.feature.applock.ui.biometrics

import androidx.compose.runtime.Composable

/** Deferred together with the rest of iOS (ADR-042): the PIN works without it. */
@Composable
internal actual fun rememberBiometrics(title: String, usePin: String, onAccepted: () -> Unit): Biometrics =
    NoBiometrics

private object NoBiometrics : Biometrics {
    override val isAvailable: Boolean = false

    override fun ask() = Unit
}
