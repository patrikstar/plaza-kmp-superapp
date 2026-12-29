package io.github.patrikstar.plaza.core.camera

import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureDevicePositionBack
import platform.AVFoundation.AVCaptureDevicePositionFront
import platform.AVFoundation.AVCaptureDeviceRotationCoordinator
import platform.AVFoundation.AVCaptureDeviceTypeBuiltInWideAngleCamera
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureSessionPreset
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravity
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.defaultDeviceWithDeviceType
import platform.CoreGraphics.CGFloat
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIDeviceOrientationDidChangeNotification
import platform.darwin.NSObjectProtocol
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create

/**
 * AVFoundation's session with one camera and one output of the caller's; [CameraPreview] shows it. Main thread only.
 *
 * @param gravity whether the whole picture is seen, or it fills the view.
 */
@OptIn(ExperimentalForeignApi::class)
public class CameraSession(
    lens: CameraLens,
    output: AVCaptureOutput,
    preset: AVCaptureSessionPreset,
    gravity: AVLayerVideoGravity,
) {
    private val session = AVCaptureSession()

    /** Starting and stopping the session blocks the thread for a moment. */
    private val queue = dispatch_queue_create("plaza.camera", null)
    private val device = deviceOf(lens)
    private var orientationObserver: NSObjectProtocol? = null

    internal val previewLayer: AVCaptureVideoPreviewLayer = AVCaptureVideoPreviewLayer(session = session).apply {
        videoGravity = gravity
    }
    private val rotation = device?.let { AVCaptureDeviceRotationCoordinator(it, previewLayer) }

    init {
        session.beginConfiguration()
        session.sessionPreset = preset
        val input = device?.let { AVCaptureDeviceInput.deviceInputWithDevice(it, error = null) }
        if (input != null && session.canAddInput(input)) session.addInput(input)
        if (session.canAddOutput(output)) session.addOutput(output)
        session.commitConfiguration()
    }

    public fun start() {
        orientationObserver = NSNotificationCenter.defaultCenter.addObserverForName(
            name = UIDeviceOrientationDidChangeNotification,
            `object` = null,
            queue = NSOperationQueue.mainQueue,
        ) { turnPreview() }
        dispatch_async(queue) { session.startRunning() }
    }

    public fun stop() {
        orientationObserver?.let(NSNotificationCenter.defaultCenter::removeObserver)
        orientationObserver = null
        dispatch_async(queue) { session.stopRunning() }
    }

    /** What is captured through [connection] will be upright. */
    public fun turnUpright(connection: AVCaptureConnection) {
        rotation?.let { connection.turn(it.videoRotationAngleForHorizonLevelCapture) }
    }

    internal fun turnPreview() {
        // The coordinator learns of the new orientation in the same pass, maybe after this call.
        dispatch_async(dispatch_get_main_queue()) {
            rotation?.let { previewLayer.connection?.turn(it.videoRotationAngleForHorizonLevelPreview) }
        }
    }
}

/** The phones Plaza runs on have both cameras; an iPad may be asked for one it doesn't have. */
private fun deviceOf(lens: CameraLens): AVCaptureDevice? = AVCaptureDevice.defaultDeviceWithDeviceType(
    deviceType = AVCaptureDeviceTypeBuiltInWideAngleCamera,
    mediaType = AVMediaTypeVideo,
    position = when (lens) {
        CameraLens.Back -> AVCaptureDevicePositionBack
        CameraLens.Front -> AVCaptureDevicePositionFront
    },
) ?: AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo)

private fun AVCaptureConnection.turn(angle: CGFloat) {
    if (isVideoRotationAngleSupported(angle)) videoRotationAngle = angle
}
