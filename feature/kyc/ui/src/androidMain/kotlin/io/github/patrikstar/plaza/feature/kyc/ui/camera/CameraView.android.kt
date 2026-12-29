package io.github.patrikstar.plaza.feature.kyc.ui.camera

import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.takePicture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import io.github.patrikstar.plaza.core.camera.CameraLens
import io.github.patrikstar.plaza.core.camera.CameraPreview
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal actual fun CameraView(
    lens: CameraLens,
    shutter: Int,
    onPicture: (jpeg: ByteArray?) -> Unit,
    modifier: Modifier,
) {
    val currentOnPicture by rememberUpdatedState(onPicture)
    val imageCapture = remember { ImageCapture.Builder().build() }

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

    CameraPreview(lens, imageCapture, modifier)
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
