package io.github.patrikstar.plaza.feature.kyc.ui.camera

import io.github.patrikstar.plaza.core.camera.CameraLens
import io.github.patrikstar.plaza.core.camera.CameraSession
import io.github.patrikstar.plaza.core.common.redrawn
import io.github.patrikstar.plaza.core.common.toJpeg
import kotlin.coroutines.resume
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.AVFoundation.AVCapturePhoto
import platform.AVFoundation.AVCapturePhotoCaptureDelegateProtocol
import platform.AVFoundation.AVCapturePhotoOutput
import platform.AVFoundation.AVCapturePhotoSettings
import platform.AVFoundation.AVCaptureSessionPresetPhoto
import platform.AVFoundation.AVLayerVideoGravityResizeAspect
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.fileDataRepresentation
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.UIKit.UIImage
import platform.darwin.NSObject

/** The camera with photos as its output; the SwiftUI app has the same in Swift. Main thread only. */
@OptIn(ExperimentalForeignApi::class)
internal class PhotoCamera(lens: CameraLens) {
    private val output = AVCapturePhotoOutput()

    /** Shows the whole picture, as it will be sent. */
    val session = CameraSession(lens, output, AVCaptureSessionPresetPhoto, AVLayerVideoGravityResizeAspect)

    // The system doesn't keep the delegate of a photo that is being taken.
    private var delegate: PhotoDelegate? = null

    /** `null` when it failed. */
    suspend fun takePicture(): ByteArray? {
        // Without a running camera this throws an Objective-C exception, which Kotlin can't catch.
        val connection = output.connectionWithMediaType(AVMediaTypeVideo)?.takeIf { it.active } ?: return null
        session.turnUpright(connection)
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

/** As on Android: small print stays readable, and a photo takes a few hundred kilobytes (the limit is 2 MB). */
private fun NSData.toSmallJpeg(): ByteArray? =
    UIImage.imageWithData(this)?.redrawn(MAX_SIDE_PIXELS)?.toJpeg(JPEG_QUALITY)

private const val MAX_SIDE_PIXELS = 1600
private const val JPEG_QUALITY = 85
