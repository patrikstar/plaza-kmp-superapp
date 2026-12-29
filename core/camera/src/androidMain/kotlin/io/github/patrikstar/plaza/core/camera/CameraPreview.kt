package io.github.patrikstar.plaza.core.camera

import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.UseCase
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.awaitCancellation

/**
 * What the camera sees; needs [CameraAccess.Granted]. The camera runs while this is on the screen.
 *
 * @param output what else the picture is for; must be the same instance in every composition.
 */
@Composable
public fun CameraPreview(
    lens: CameraLens,
    output: UseCase,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var surfaceRequest by remember { mutableStateOf<SurfaceRequest?>(null) }

    LaunchedEffect(lens, output, lifecycleOwner) {
        val provider = ProcessCameraProvider.awaitInstance(context)
        val preview = Preview.Builder().build().apply { setSurfaceProvider { surfaceRequest = it } }
        try {
            provider.bindToLifecycle(lifecycleOwner, provider.selectorOf(lens), preview, output)
            awaitCancellation()
        } finally {
            provider.unbind(preview, output)
        }
    }

    surfaceRequest?.let { CameraXViewfinder(surfaceRequest = it, modifier = modifier, contentScale = contentScale) }
}

/** Tablets and emulators may have only one camera. */
private fun ProcessCameraProvider.selectorOf(lens: CameraLens): CameraSelector {
    val (wanted, other) = when (lens) {
        CameraLens.Back -> CameraSelector.DEFAULT_BACK_CAMERA to CameraSelector.DEFAULT_FRONT_CAMERA
        CameraLens.Front -> CameraSelector.DEFAULT_FRONT_CAMERA to CameraSelector.DEFAULT_BACK_CAMERA
    }
    return if (hasCamera(wanted)) wanted else other
}
