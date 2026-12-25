package io.github.patrikstar.plaza.server.common

/** Whether it begins like a JPEG. Nothing is decoded: that is a risk with untrusted pictures, and of no use here (ADR-039). */
val ByteArray.isJpeg: Boolean
    get() = size > JPEG_START.size && JPEG_START.indices.all { this[it] == JPEG_START[it] }

/** The marker every JPEG begins with. */
private val JPEG_START = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
