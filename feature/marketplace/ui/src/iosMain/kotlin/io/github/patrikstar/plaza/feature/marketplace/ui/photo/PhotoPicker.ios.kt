package io.github.patrikstar.plaza.feature.marketplace.ui.photo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.uikit.LocalUIViewController
import io.github.patrikstar.plaza.core.common.redrawn
import io.github.patrikstar.plaza.core.common.toJpeg
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.PickedPhoto
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.Foundation.NSItemProvider
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerConfigurationSelectionOrdered
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIImage
import platform.darwin.NSObject

@Composable
internal actual fun rememberPhotoPicker(onPicked: (photos: List<PickedPhoto>, unreadable: Int) -> Unit): PhotoPicker {
    val screen = LocalUIViewController.current
    val scope = rememberCoroutineScope()
    val currentOnPicked by rememberUpdatedState(onPicked)
    var isReading by remember { mutableStateOf(false) }
    // The picker doesn't keep its delegate.
    val delegate = remember(scope) {
        PickerDelegate(scope, onReading = { isReading = it }) { photos, unreadable ->
            currentOnPicked(photos, unreadable)
        }
    }
    return PhotoPicker(isReading) {
        val configuration = PHPickerConfiguration().apply {
            filter = PHPickerFilter.imagesFilter
            selectionLimit = MAX_PICKED.toLong()
            selection = PHPickerConfigurationSelectionOrdered
        }
        val picker = PHPickerViewController(configuration)
        picker.delegate = delegate
        screen.presentViewController(picker, animated = true, completion = null)
    }
}

private class PickerDelegate(
    private val scope: CoroutineScope,
    private val onReading: (Boolean) -> Unit,
    private val onPicked: (List<PickedPhoto>, Int) -> Unit,
) : NSObject(),
    PHPickerViewControllerDelegateProtocol {
    override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
        picker.dismissViewControllerAnimated(true, completion = null)
        val providers = didFinishPicking.filterIsInstance<PHPickerResult>().map { it.itemProvider }
        if (providers.isEmpty()) return
        onReading(true)
        scope.launch {
            // One after another: a big photo takes tens of megabytes while it is being read.
            val photos = providers.map { provider ->
                provider.loadPicture()?.let { file -> withContext(Dispatchers.Default) { file.toPickedPhoto() } }
            }
            onReading(false)
            onPicked(photos.filterNotNull(), photos.count { it == null })
        }
    }
}

private suspend fun NSItemProvider.loadPicture(): NSData? = suspendCancellableCoroutine { continuation ->
    loadDataRepresentationForTypeIdentifier(IMAGE_TYPE) { data, _ -> continuation.resume(data) }
}

private fun NSData.toPickedPhoto(): PickedPhoto? {
    val picture = UIImage.imageWithData(this) ?: return null
    return PickedPhoto(
        full = picture.toJpeg(PhotoSize.Full) ?: return null,
        preview = picture.toJpeg(PhotoSize.Preview) ?: return null,
    )
}

private fun UIImage.toJpeg(target: PhotoSize): ByteArray? {
    val small = redrawn(target.maxSidePixels)
    return JPEG_QUALITIES.firstNotNullOfOrNull { quality ->
        small.toJpeg(quality)?.takeIf { it.size <= target.maxBytes }
    }
}

private const val IMAGE_TYPE = "public.image"
