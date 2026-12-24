package io.github.patrikstar.plaza.feature.kyc.ui.camera

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import platform.CoreGraphics.CGRectZero
import platform.QuartzCore.CATransaction
import platform.UIKit.UIView

@OptIn(ExperimentalForeignApi::class)
@Composable
internal actual fun CameraView(
    lens: CameraLens,
    shutter: Int,
    onPicture: (jpeg: ByteArray?) -> Unit,
    modifier: Modifier,
) {
    val currentOnPicture by rememberUpdatedState(onPicture)
    val camera = remember(lens) { PhotoCamera(lens) }
    DisposableEffect(camera) {
        camera.start()
        onDispose(camera::stop)
    }
    LaunchedEffect(shutter) {
        if (shutter != 0) currentOnPicture(camera.takePicture())
    }
    UIKitView(factory = { CameraPreview(camera) }, modifier = modifier)
}

/** A layer isn't laid out by itself. */
@OptIn(ExperimentalForeignApi::class)
private class CameraPreview(private val camera: PhotoCamera) : UIView(frame = CGRectZero.readValue()) {
    init {
        layer.addSublayer(camera.previewLayer)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        camera.previewLayer.frame = bounds
        CATransaction.commit()
        camera.turnPreview()
    }
}
