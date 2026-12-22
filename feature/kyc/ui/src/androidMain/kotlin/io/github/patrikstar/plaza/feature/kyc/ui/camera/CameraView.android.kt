package io.github.patrikstar.plaza.feature.kyc.ui.camera

import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.takePicture
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext

@Composable
internal actual fun CameraView(
    lens: CameraLens,
    shutter: Int,
    onPicture: (jpeg: ByteArray?) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnPicture by rememberUpdatedState(onPicture)
    val imageCapture = remember { ImageCapture.Builder().build() }
    var surfaceRequest by remember { mutableStateOf<SurfaceRequest?>(null) }

    LaunchedEffect(lens, lifecycleOwner) {
        val provider = ProcessCameraProvider.awaitInstance(context)
        val preview = Preview.Builder().build().apply { setSurfaceProvider { surfaceRequest = it } }
        try {
            provider.bindToLifecycle(lifecycleOwner, provider.selectorOf(lens), preview, imageCapture)
            awaitCancellation()
        } finally {
            provider.unbind(preview, imageCapture)
        }
    }

    LaunchedEffect(shutter) {
        if (shutter == 0) return@LaunchedEffect
        val jpeg = try {
            imageCapture.takePicture().use { picture -> withContext(Dispatchers.Default) { picture.toJpeg() } }
        } catch (exception: ImageCaptureException) {
            Log.w(TAG, "No picture", exception)
            null
        }
        currentOnPicture(jpeg)
    }

    surfaceRequest?.let { CameraXViewfinder(surfaceRequest = it, modifier = modifier) }
}

/** Tablets and emulators may have only one camera. */
private fun ProcessCameraProvider.selectorOf(lens: CameraLens): CameraSelector {
    val (wanted, other) = when (lens) {
        CameraLens.Back -> CameraSelector.DEFAULT_BACK_CAMERA to CameraSelector.DEFAULT_FRONT_CAMERA
        CameraLens.Front -> CameraSelector.DEFAULT_FRONT_CAMERA to CameraSelector.DEFAULT_BACK_CAMERA
    }
    return if (hasCamera(wanted)) wanted else other
}

/** Encoded anew, which also leaves out the metadata of the camera's file, such as the place. */
private fun ImageProxy.toJpeg(): ByteArray {
    val picture = toBitmap()
    val scale = minOf(1f, MAX_SIDE_PIXELS / maxOf(picture.width, picture.height))
    val upright = Matrix().apply {
        postScale(scale, scale)
        postRotate(imageInfo.rotationDegrees.toFloat())
    }
    val result = Bitmap.createBitmap(picture, 0, 0, picture.width, picture.height, upright, true)
    return ByteArrayOutputStream().also { result.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }.toByteArray()
}

/** Small print on a document stays readable, and a photo takes a few hundred kilobytes (the limit is 2 MB). */
private const val MAX_SIDE_PIXELS = 1600f
private const val JPEG_QUALITY = 85
private const val TAG = "KycCamera"
