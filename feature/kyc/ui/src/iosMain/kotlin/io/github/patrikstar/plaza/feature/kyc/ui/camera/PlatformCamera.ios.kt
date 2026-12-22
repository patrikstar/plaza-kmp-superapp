package io.github.patrikstar.plaza.feature.kyc.ui.camera

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Deferred together with the rest of iOS (ADR-039). */
@Composable
internal actual fun rememberCameraAccess(): CameraAccess = CameraAccess.Unavailable

@Composable
internal actual fun CameraView(
    lens: CameraLens,
    shutter: Int,
    onPicture: (jpeg: ByteArray?) -> Unit,
    modifier: Modifier,
) = Unit
