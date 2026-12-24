package io.github.patrikstar.plaza.feature.kyc.ui.camera

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.requestAccessForMediaType
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString

/**
 * iOS asks once, and after a refusal only the system settings can change it. It restarts the app when they do, so nothing
 * here has to watch for that.
 */
@Composable
internal actual fun rememberCameraAccess(): CameraAccess {
    val hasCamera = remember { AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) != null }
    var status by remember { mutableStateOf(AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)) }
    LaunchedEffect(Unit) {
        if (!hasCamera || status != AVAuthorizationStatusNotDetermined) return@LaunchedEffect
        askForCamera()
        status = AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)
    }
    return when {
        !hasCamera -> CameraAccess.Unavailable
        status == AVAuthorizationStatusAuthorized -> CameraAccess.Granted
        status == AVAuthorizationStatusNotDetermined -> CameraAccess.Asking
        else -> CameraAccess.Denied(::openAppSettings)
    }
}

private suspend fun askForCamera(): Boolean = suspendCancellableCoroutine { continuation ->
    AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { isGranted -> continuation.resume(isGranted) }
}

private fun openAppSettings() {
    val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
    UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any>(), completionHandler = null)
}
