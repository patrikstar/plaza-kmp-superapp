package io.github.patrikstar.plaza.core.camera

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import platform.CoreGraphics.CGRectZero
import platform.QuartzCore.CATransaction
import platform.UIKit.UIView

/** What the camera sees; needs [CameraAccess.Granted]. [session] runs while this is on the screen. */
@Composable
public fun CameraPreview(session: CameraSession, modifier: Modifier = Modifier) {
    DisposableEffect(session) {
        session.start()
        onDispose(session::stop)
    }
    UIKitView(factory = { CameraPreviewView(session) }, modifier = modifier)
}

/** A layer isn't laid out by itself. */
@OptIn(ExperimentalForeignApi::class)
private class CameraPreviewView(private val session: CameraSession) : UIView(frame = CGRectZero.readValue()) {
    init {
        layer.addSublayer(session.previewLayer)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        session.previewLayer.frame = bounds
        CATransaction.commit()
        session.turnPreview()
    }
}
