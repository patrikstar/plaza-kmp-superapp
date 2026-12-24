package io.github.patrikstar.plaza.feature.kyc.ui.camera

import io.github.patrikstar.plaza.core.common.toByteArray
import kotlin.coroutines.resume
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureDevicePositionBack
import platform.AVFoundation.AVCaptureDevicePositionFront
import platform.AVFoundation.AVCaptureDeviceRotationCoordinator
import platform.AVFoundation.AVCaptureDeviceTypeBuiltInWideAngleCamera
import platform.AVFoundation.AVCapturePhoto
import platform.AVFoundation.AVCapturePhotoCaptureDelegateProtocol
import platform.AVFoundation.AVCapturePhotoOutput
import platform.AVFoundation.AVCapturePhotoSettings
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureSessionPresetPhoto
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspect
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.defaultDeviceWithDeviceType
import platform.AVFoundation.fileDataRepresentation
import platform.CoreGraphics.CGFloat
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIDeviceOrientationDidChangeNotification
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.darwin.NSObject
import platform.darwin.NSObjectProtocol
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create

/** AVFoundation's session with one camera and photos as its output; the SwiftUI app has the same in Swift. Main thread only. */
@OptIn(ExperimentalForeignApi::class)
internal class PhotoCamera(lens: CameraLens) {
    private val session = AVCaptureSession()
    private val output = AVCapturePhotoOutput()

    /** Starting and stopping the session blocks the thread for a moment. */
    private val queue = dispatch_queue_create("plaza.kyc.camera", null)
    private val device = deviceOf(lens)

    // The system doesn't keep the delegate of a photo that is being taken.
    private var delegate: PhotoDelegate? = null
    private var orientationObserver: NSObjectProtocol? = null

    /** The whole picture, as it will be sent. */
    val previewLayer: AVCaptureVideoPreviewLayer = AVCaptureVideoPreviewLayer(session = session).apply {
        videoGravity = AVLayerVideoGravityResizeAspect
    }
    private val rotation = device?.let { AVCaptureDeviceRotationCoordinator(it, previewLayer) }

    init {
        session.beginConfiguration()
        session.sessionPreset = AVCaptureSessionPresetPhoto
        val input = device?.let { AVCaptureDeviceInput.deviceInputWithDevice(it, error = null) }
        if (input != null && session.canAddInput(input)) session.addInput(input)
        if (session.canAddOutput(output)) session.addOutput(output)
        session.commitConfiguration()
    }

    fun start() {
        orientationObserver = NSNotificationCenter.defaultCenter.addObserverForName(
            name = UIDeviceOrientationDidChangeNotification,
            `object` = null,
            queue = NSOperationQueue.mainQueue,
        ) { turnPreview() }
        dispatch_async(queue) { session.startRunning() }
    }

    fun stop() {
        orientationObserver?.let(NSNotificationCenter.defaultCenter::removeObserver)
        orientationObserver = null
        dispatch_async(queue) { session.stopRunning() }
    }

    fun turnPreview() {
        // The coordinator learns of the new orientation in the same pass, maybe after this call.
        dispatch_async(dispatch_get_main_queue()) {
            rotation?.let { previewLayer.connection?.turn(it.videoRotationAngleForHorizonLevelPreview) }
        }
    }

    /** `null` when it failed. */
    suspend fun takePicture(): ByteArray? {
        // Without a running camera this throws an Objective-C exception, which Kotlin can't catch.
        val connection = output.connectionWithMediaType(AVMediaTypeVideo)?.takeIf { it.active } ?: return null
        rotation?.let { connection.turn(it.videoRotationAngleForHorizonLevelCapture) }
        val file = suspendCancellableCoroutine { continuation ->
            val delegate = PhotoDelegate { continuation.resume(it) }
            this.delegate = delegate
            output.capturePhotoWithSettings(AVCapturePhotoSettings(), delegate)
        }
        delegate = null
        return file?.let { withContext(Dispatchers.Default) { it.toSmallJpeg() } }
    }
}

private class PhotoDelegate(private val onFile: (NSData?) -> Unit) :
    NSObject(),
    AVCapturePhotoCaptureDelegateProtocol {
    override fun captureOutput(
        output: AVCapturePhotoOutput,
        didFinishProcessingPhoto: AVCapturePhoto,
        error: NSError?,
    ) = onFile(if (error == null) didFinishProcessingPhoto.fileDataRepresentation() else null)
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

/** Drawn anew: upright, and without the metadata of the camera's file, such as the place. */
@OptIn(ExperimentalForeignApi::class)
private fun NSData.toSmallJpeg(): ByteArray? {
    val picture = UIImage.imageWithData(this) ?: return null
    val (width, height) = picture.size.useContents { width to height }
    val scale = minOf(1.0, MAX_SIDE_PIXELS / maxOf(width, height))
    val size = CGSizeMake(width * scale, height * scale)
    val format = UIGraphicsImageRendererFormat().apply {
        // Pixels, not the points of this screen.
        this.scale = 1.0
        opaque = true
    }
    val small = UIGraphicsImageRenderer(size = size, format = format).imageWithActions {
        picture.drawInRect(CGRectMake(0.0, 0.0, width * scale, height * scale))
    }
    return UIImageJPEGRepresentation(small, JPEG_QUALITY)?.toByteArray()
}

/** As on Android: small print stays readable, and a photo takes a few hundred kilobytes (the limit is 2 MB). */
private const val MAX_SIDE_PIXELS = 1600.0
private const val JPEG_QUALITY = 0.85
