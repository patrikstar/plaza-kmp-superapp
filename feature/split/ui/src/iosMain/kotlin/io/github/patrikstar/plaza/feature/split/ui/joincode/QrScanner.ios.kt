package io.github.patrikstar.plaza.feature.split.ui.joincode

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import io.github.patrikstar.plaza.core.camera.CameraLens
import io.github.patrikstar.plaza.core.camera.CameraPreview
import io.github.patrikstar.plaza.core.camera.CameraSession
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureMetadataOutput
import platform.AVFoundation.AVCaptureMetadataOutputObjectsDelegateProtocol
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureSessionPresetHigh
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMetadataMachineReadableCodeObject
import platform.AVFoundation.AVMetadataObjectTypeQRCode
import platform.darwin.NSObject
import platform.darwin.dispatch_get_main_queue

@Composable
internal actual fun QrScanner(onCode: (String) -> Unit, modifier: Modifier) {
    val currentOnCode by rememberUpdatedState(onCode)
    val reader = remember { QrReader { currentOnCode(it) } }
    CameraPreview(reader.session, modifier)
}

/** The camera with QR codes as its output. Main thread only. */
private class QrReader(onCode: (String) -> Unit) {
    private val output = AVCaptureMetadataOutput()

    // The output doesn't keep its delegate.
    private val delegate = QrDelegate(onCode)

    val session = CameraSession(
        CameraLens.Back,
        output,
        AVCaptureSessionPresetHigh,
        AVLayerVideoGravityResizeAspectFill,
    )

    init {
        output.setMetadataObjectsDelegate(delegate, dispatch_get_main_queue())
        // Known only once the output belongs to a session with a camera. A type that isn't there throws an Objective-C
        // exception, which Kotlin can't catch.
        if (AVMetadataObjectTypeQRCode in output.availableMetadataObjectTypes) {
            output.metadataObjectTypes = listOf(AVMetadataObjectTypeQRCode)
        }
    }
}

private class QrDelegate(private val onCode: (String) -> Unit) :
    NSObject(),
    AVCaptureMetadataOutputObjectsDelegateProtocol {
    override fun captureOutput(
        output: AVCaptureOutput,
        didOutputMetadataObjects: List<*>,
        fromConnection: AVCaptureConnection,
    ) = didOutputMetadataObjects
        .mapNotNull { (it as? AVMetadataMachineReadableCodeObject)?.stringValue }
        .forEach(onCode)
}
