package io.github.patrikstar.plaza.feature.applock.ui.biometrics

import androidx.compose.runtime.Composable

/** The device's fingerprint or face recognition. */
internal interface Biometrics {
    /** The person has set it up, and it is strong enough for a bank. */
    val isAvailable: Boolean

    /** Opens the system's prompt. Without a recognized person it only closes: the PIN pad is behind it. */
    fun ask()
}

/** @param usePin the prompt's button that closes it. */
@Composable
internal expect fun rememberBiometrics(title: String, usePin: String, onAccepted: () -> Unit): Biometrics
