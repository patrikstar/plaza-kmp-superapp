package io.github.patrikstar.plaza.feature.kyc.ui.camera

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

internal enum class CameraLens { Back, Front }

/** May the app use the camera? */
internal sealed interface CameraAccess {
    data object Granted : CameraAccess

    /** The system is asking the user right now. */
    data object Asking : CameraAccess

    /** [ask]: again, or in the system settings once the system no longer asks. */
    class Denied(val ask: () -> Unit) : CameraAccess

    /** No camera, or this client can't use it yet. */
    data object Unavailable : CameraAccess
}

/** Asks for the permission when it's missing. */
@Composable
internal expect fun rememberCameraAccess(): CameraAccess

/**
 * What the camera sees; needs [CameraAccess.Granted]. Pictures are upright JPEGs without metadata, small enough for the
 * server, and only in memory: they don't get into the gallery.
 *
 * @param shutter each new value takes a picture; `0` is none yet.
 * @param onPicture `null` when it failed.
 */
@Composable
internal expect fun CameraView(
    lens: CameraLens,
    shutter: Int,
    onPicture: (jpeg: ByteArray?) -> Unit,
    modifier: Modifier = Modifier,
)
