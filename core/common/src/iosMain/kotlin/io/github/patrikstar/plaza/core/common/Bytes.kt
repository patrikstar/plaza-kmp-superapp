package io.github.patrikstar.plaza.core.common

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.posix.memcpy

/** A copy of what iOS gives, such as a photo. */
@OptIn(ExperimentalForeignApi::class)
public fun NSData.toByteArray(): ByteArray {
    val bytes = ByteArray(length.toInt())
    // An empty array has no address to copy to.
    if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), this.bytes, length) }
    return bytes
}
