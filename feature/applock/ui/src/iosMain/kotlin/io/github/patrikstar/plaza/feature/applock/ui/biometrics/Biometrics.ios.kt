package io.github.patrikstar.plaza.feature.applock.ui.biometrics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.cinterop.ExperimentalForeignApi
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthenticationWithBiometrics
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/** Face ID or Touch ID, whichever the device has. The first time iOS asks whether Plaza may use Face ID. */
@Composable
internal actual fun rememberBiometrics(title: String, usePin: String, onAccepted: () -> Unit): Biometrics {
    var canAuthenticate by remember { mutableStateOf(hasBiometrics()) }
    // The person may come back from the system settings.
    LifecycleResumeEffect(Unit) {
        canAuthenticate = hasBiometrics()
        onPauseOrDispose {}
    }
    val currentTitle by rememberUpdatedState(title)
    val currentUsePin by rememberUpdatedState(usePin)
    val currentOnAccepted by rememberUpdatedState(onAccepted)
    return remember {
        object : Biometrics {
            override val isAvailable: Boolean get() = canAuthenticate

            override fun ask() {
                if (!canAuthenticate) return
                // A new one each time: a context remembers that it has already recognized the person.
                val context = LAContext().apply { localizedFallbackTitle = currentUsePin }
                context.evaluatePolicy(
                    policy = LAPolicyDeviceOwnerAuthenticationWithBiometrics,
                    localizedReason = currentTitle,
                ) { isRecognized, _ ->
                    // Comes on a thread of the system.
                    dispatch_async(dispatch_get_main_queue()) { if (isRecognized) currentOnAccepted() }
                }
            }
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun hasBiometrics(): Boolean =
    LAContext().canEvaluatePolicy(LAPolicyDeviceOwnerAuthenticationWithBiometrics, error = null)
