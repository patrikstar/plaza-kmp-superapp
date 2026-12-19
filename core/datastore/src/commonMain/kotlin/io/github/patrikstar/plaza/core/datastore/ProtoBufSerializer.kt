package io.github.patrikstar.plaza.core.datastore

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.okio.OkioSerializer
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.protobuf.ProtoBuf
import okio.BufferedSink
import okio.BufferedSource

/**
 * Writes [T] in the Protocol Buffers wire format (ADR-025): the multiplatform stand-in for Proto DataStore's
 * generated classes. An unreadable file is a [CorruptionException], so DataStore's corruption handler can replace it.
 */
@OptIn(ExperimentalSerializationApi::class) // ProtoBuf is still experimental in kotlinx.serialization.
public class ProtoBufSerializer<T>(
    private val serializer: KSerializer<T>,
    override val defaultValue: T,
) : OkioSerializer<T> {

    override suspend fun readFrom(source: BufferedSource): T {
        // Read outside the try: a failing file system is an I/O error, not a corrupted file.
        val bytes = source.readByteArray()
        // Broken bytes surface as several exception types (SerializationException, IndexOutOfBounds, …); decoding is
        // pure and never suspends, so anything thrown here means the file is unreadable.
        return try {
            ProtoBuf.decodeFromByteArray(serializer, bytes)
        } catch (unreadable: Exception) {
            throw CorruptionException("Unreadable ${serializer.descriptor.serialName}", unreadable)
        }
    }

    override suspend fun writeTo(t: T, sink: BufferedSink) {
        sink.write(ProtoBuf.encodeToByteArray(serializer, t))
    }
}
