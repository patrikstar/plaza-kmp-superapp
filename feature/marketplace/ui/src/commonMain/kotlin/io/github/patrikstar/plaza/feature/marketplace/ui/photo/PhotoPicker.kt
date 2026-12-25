package io.github.patrikstar.plaza.feature.marketplace.ui.photo

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.PickedPhoto

/**
 * The system's own photo picker: the app sees only what the user picks, so it asks for no permission.
 *
 * @property isReading the picked photos are being made smaller.
 */
internal class PhotoPicker(val isReading: Boolean, val open: () -> Unit)

/**
 * @param onPicked the photos in the order of picking, and how many more can't be read. Not called when the user picks
 *   nothing.
 */
@Composable
internal expect fun rememberPhotoPicker(onPicked: (photos: List<PickedPhoto>, unreadable: Int) -> Unit): PhotoPicker

/** As many as a listing may have; the form tells when there is less room. */
internal const val MAX_PICKED = 8

/** How a photo is made smaller. The server refuses files over [maxBytes] (ADR-050). */
internal enum class PhotoSize(val maxSidePixels: Int, val maxBytes: Int) {
    Full(maxSidePixels = 1_600, maxBytes = 1_000_000),
    Preview(maxSidePixels = 400, maxBytes = 100_000),
}

/** Tried from the best to the first one that makes the file small enough; for almost any photo that is the first. */
internal val JPEG_QUALITIES = listOf(85, 70, 55, 40, 25)
