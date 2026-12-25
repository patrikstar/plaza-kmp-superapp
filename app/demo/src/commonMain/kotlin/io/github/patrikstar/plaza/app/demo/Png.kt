package io.github.patrikstar.plaza.app.demo

import kotlinx.io.Buffer
import kotlinx.io.readByteArray

/** @param rows RGB rows, each after its filter byte. They aren't compressed: these files never leave the device. */
internal fun encodePng(width: Int, height: Int, rows: ByteArray): ByteArray {
    val header = Buffer().apply {
        writeInt(width)
        writeInt(height)
        // Eight bits a channel, RGB; the usual compression and filter; not interlaced.
        write(byteArrayOf(8, 2, 0, 0, 0))
    }
    return Buffer().apply {
        write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        writeChunk("IHDR", header.readByteArray())
        writeChunk("IDAT", zlibStored(rows))
        writeChunk("IEND", ByteArray(0))
    }.readByteArray()
}

private fun Buffer.writeChunk(type: String, data: ByteArray) {
    val content = type.encodeToByteArray() + data
    writeInt(data.size)
    write(content)
    writeInt(crc32(content))
}

/** A zlib stream (RFC 1950) of blocks that are stored as they are. */
private fun zlibStored(data: ByteArray): ByteArray = Buffer().apply {
    write(byteArrayOf(0x78, 0x01))
    for (start in data.indices step MAX_BLOCK) {
        val end = minOf(start + MAX_BLOCK, data.size)
        val length = end - start
        writeByte(if (end == data.size) 1 else 0)
        write(littleEndian(length) + littleEndian(length.inv()))
        write(data, start, end)
    }
    writeInt(adler32(data))
}.readByteArray()

private fun littleEndian(value: Int) = byteArrayOf(value.toByte(), (value shr 8).toByte())

private fun crc32(data: ByteArray): Int = data.fold(-1) { crc, byte ->
    (0 until 8).fold(crc xor (byte.toInt() and 0xFF)) { rest, _ ->
        if (rest and 1 == 1) (rest ushr 1) xor CRC_POLYNOMIAL else rest ushr 1
    }
}.inv()

private fun adler32(data: ByteArray): Int {
    var a = 1
    var b = 0
    for (byte in data) {
        a = (a + (byte.toInt() and 0xFF)) % ADLER_MODULUS
        b = (b + a) % ADLER_MODULUS
    }
    return (b shl 16) or a
}

private const val MAX_BLOCK = 65_535
private const val CRC_POLYNOMIAL = 0xEDB88320.toInt()
private const val ADLER_MODULUS = 65_521
