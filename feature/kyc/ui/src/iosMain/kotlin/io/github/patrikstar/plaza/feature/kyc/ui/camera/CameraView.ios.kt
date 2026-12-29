package io.github.patrikstar.plaza.feature.kyc.ui.camera

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import io.github.patrikstar.plaza.core.camera.CameraLens
import io.github.patrikstar.plaza.core.camera.CameraPreview

@Composable
internal actual fun CameraView(
    lens: CameraLens,
    shutter: Int,
    onPicture: (jpeg: ByteArray?) -> Unit,
    modifier: Modifier,
) {
    val currentOnPicture by rememberUpdatedState(onPicture)
    val camera = remember(lens) { PhotoCamera(lens) }
    LaunchedEffect(shutter) {
        if (shutter != 0) currentOnPicture(camera.takePicture())
    }
    CameraPreview(camera.session, modifier)
}
