package io.github.patrikstar.plaza.feature.applock.ui.biometrics

import android.content.Context
import androidx.biometric.AuthenticationRequest
import androidx.biometric.AuthenticationRequest.Biometric
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.compose.rememberAuthenticationLauncher
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

@Composable
internal actual fun rememberBiometrics(title: String, usePin: String, onAccepted: () -> Unit): Biometrics {
    val context = LocalContext.current
    var canAuthenticate by remember { mutableStateOf(context.hasStrongBiometrics()) }
    // The person may come back from the system settings.
    LifecycleResumeEffect(context) {
        canAuthenticate = context.hasStrongBiometrics()
        onPauseOrDispose {}
    }
    val currentOnAccepted by rememberUpdatedState(onAccepted)
    val launcher = rememberAuthenticationLauncher { result -> if (result.isSuccess()) currentOnAccepted() }
    val request by rememberUpdatedState(
        AuthenticationRequest.biometricRequest(
            title,
            Biometric.Fallback.CustomOption(usePin, Biometric.Fallback.ICON_TYPE_PASSWORD),
        ) {
            setMinStrength(Biometric.Strength.Class3())
            // A recognized face opens the app at once, like a fingerprint does.
            setIsConfirmationRequired(false)
        },
    )
    return remember(launcher) {
        object : Biometrics {
            override val isAvailable: Boolean get() = canAuthenticate

            override fun ask() {
                if (canAuthenticate) launcher.launch(request)
            }
        }
    }
}

private fun Context.hasStrongBiometrics(): Boolean =
    BiometricManager.from(this).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
