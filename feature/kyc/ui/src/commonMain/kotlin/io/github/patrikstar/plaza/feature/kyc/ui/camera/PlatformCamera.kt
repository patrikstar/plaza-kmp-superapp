package io.github.patrikstar.plaza.feature.kyc.ui.camera

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.patrikstar.plaza.core.camera.CameraAccess
import io.github.patrikstar.plaza.core.camera.CameraLens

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
