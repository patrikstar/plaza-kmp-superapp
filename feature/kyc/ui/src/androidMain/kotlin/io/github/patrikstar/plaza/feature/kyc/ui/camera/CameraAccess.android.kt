package io.github.patrikstar.plaza.feature.kyc.ui.camera

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

@Composable
internal actual fun rememberCameraAccess(): CameraAccess {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var isGranted by remember { mutableStateOf(context.canUseCamera()) }
    // Survives a rotation under the system's dialog, which would otherwise be asked for twice.
    var isAsking by rememberSaveable { mutableStateOf(false) }
    var wasAsked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(RequestPermission()) { granted ->
        isGranted = granted
        isAsking = false
    }

    fun ask() {
        wasAsked = true
        isAsking = true
        launcher.launch(Manifest.permission.CAMERA)
    }

    // The user may come back from the system settings.
    LifecycleResumeEffect(Unit) {
        isGranted = context.canUseCamera()
        onPauseOrDispose {}
    }
    val hasCamera = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    LaunchedEffect(Unit) {
        if (hasCamera && !isGranted && !wasAsked) ask()
    }

    return when {
        !hasCamera -> CameraAccess.Unavailable
        isGranted -> CameraAccess.Granted
        isAsking || !wasAsked -> CameraAccess.Asking
        else -> CameraAccess.Denied {
            // After two refusals Android answers for the user without a dialog.
            if (activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == true) {
                ask()
            } else {
                context.openAppSettings()
            }
        }
    }
}

private fun Context.canUseCamera(): Boolean =
    checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private fun Context.openAppSettings() {
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
}
