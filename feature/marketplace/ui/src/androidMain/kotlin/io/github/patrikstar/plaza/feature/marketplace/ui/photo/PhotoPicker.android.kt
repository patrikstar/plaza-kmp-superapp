package io.github.patrikstar.plaza.feature.marketplace.ui.photo

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.exifinterface.media.ExifInterface
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.PickedPhoto
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberPhotoPicker(onPicked: (photos: List<PickedPhoto>, unreadable: Int) -> Unit): PhotoPicker {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val currentOnPicked by rememberUpdatedState(onPicked)
    var isReading by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(PickMultipleVisualMedia(MAX_PICKED)) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        isReading = true
        scope.launch {
            // One after another: a big photo takes tens of megabytes while it is being read.
            val photos = withContext(Dispatchers.Default) { uris.map { resolver.readPhoto(it) } }
            isReading = false
            currentOnPicked(photos.filterNotNull(), photos.count { it == null })
        }
    }
    return PhotoPicker(isReading) { launcher.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
}

/** `null` when it isn't a picture this device can read, or can't be opened, e.g. one in a cloud without a connection. */
private fun ContentResolver.readPhoto(uri: Uri): PickedPhoto? {
    val full = try {
        readUpright(uri, PhotoSize.Full.maxSidePixels)
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } ?: return null
    return PickedPhoto(
        full = full.toJpeg(PhotoSize.Full) ?: return null,
        preview = full.scaledTo(PhotoSize.Preview.maxSidePixels).toJpeg(PhotoSize.Preview) ?: return null,
    )
}

/** Drawn anew: upright, on white where it was transparent, and without the file's metadata, such as the place. */
private fun ContentResolver.readUpright(uri: Uri, maxSide: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    // Only every n-th pixel, but still not fewer than needed.
    val options = BitmapFactory.Options().apply {
        inSampleSize = (max(bounds.outWidth, bounds.outHeight) / maxSide).coerceAtLeast(1).takeHighestOneBit()
    }
    val decoded = openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
    val exif = openInputStream(uri)?.use(::ExifInterface)
    val turn = Matrix().apply {
        if (exif?.isFlipped == true) postScale(-1f, 1f)
        postRotate(exif?.rotationDegrees?.toFloat() ?: 0f)
    }
    val upright = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, turn, true)
    return upright.scaledTo(maxSide)
}

private fun Bitmap.scaledTo(maxSide: Int): Bitmap {
    val scale = minOf(1f, maxSide.toFloat() / max(width, height))
    val target = Bitmap.createBitmap(
        (width * scale).roundToInt().coerceAtLeast(1),
        (height * scale).roundToInt().coerceAtLeast(1),
        Bitmap.Config.ARGB_8888,
    )
    val canvas = Canvas(target)
    canvas.drawColor(Color.WHITE)
    canvas.scale(target.width.toFloat() / width, target.height.toFloat() / height)
    canvas.drawBitmap(this, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
    return target
}

private fun Bitmap.toJpeg(size: PhotoSize): ByteArray? = JPEG_QUALITIES.firstNotNullOfOrNull { quality ->
    ByteArrayOutputStream()
        .also { compress(Bitmap.CompressFormat.JPEG, quality, it) }
        .toByteArray()
        .takeIf { it.size in 1..size.maxBytes }
}
