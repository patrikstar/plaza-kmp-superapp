package io.github.patrikstar.plaza.core.common

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.UIKit.UIColor
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation

/**
 * Drawn anew, not longer than [maxSidePixels] on either side: upright, on white where it was transparent, and without the
 * file's metadata, such as the place.
 */
@OptIn(ExperimentalForeignApi::class)
public fun UIImage.redrawn(maxSidePixels: Int): UIImage {
    val (width, height) = size.useContents { width to height }
    val scale = minOf(1.0, maxSidePixels / maxOf(width, height))
    val format = UIGraphicsImageRendererFormat().apply {
        // Pixels, not the points of this screen.
        this.scale = 1.0
        opaque = true
    }
    val bounds = CGRectMake(0.0, 0.0, width * scale, height * scale)
    return UIGraphicsImageRenderer(size = CGSizeMake(width * scale, height * scale), format = format)
        .imageWithActions { context ->
            UIColor.whiteColor.setFill()
            context?.fillRect(bounds)
            drawInRect(bounds)
        }
}

/** @param quality percent, as on Android. */
public fun UIImage.toJpeg(quality: Int): ByteArray? = UIImageJPEGRepresentation(this, quality / 100.0)?.toByteArray()
