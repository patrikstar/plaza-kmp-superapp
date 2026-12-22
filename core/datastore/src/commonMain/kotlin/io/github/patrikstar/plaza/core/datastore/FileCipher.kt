package io.github.patrikstar.plaza.core.datastore

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.okio.OkioSerializer
import okio.Buffer
import okio.BufferedSink
import okio.BufferedSource

/** Encrypts a whole small file. What [decrypt] gets may have been changed or cut: it must notice and throw. */
public interface FileCipher {
    public fun encrypt(plain: ByteArray): ByteArray

    public fun decrypt(encrypted: ByteArray): ByteArray
}

/**
 * A cipher with a key that never leaves the device's key storage (Android Keystore, iOS Keychain), made on first use.
 *
 * @param keyName one per file. Never renamed once released: the file couldn't be read any more.
 */
public expect fun deviceFileCipher(keyName: String): FileCipher

/**
 * The same file, encrypted with [cipher] (ADR-034). A file it can't decrypt (written before encryption, or the key is
 * gone) is a [CorruptionException], so DataStore's corruption handler replaces it like any other unreadable file.
 */
public fun <T> OkioSerializer<T>.encrypted(cipher: FileCipher): OkioSerializer<T> = EncryptedSerializer(this, cipher)

private class EncryptedSerializer<T>(
    private val plain: OkioSerializer<T>,
    private val cipher: FileCipher,
) : OkioSerializer<T> {

    override val defaultValue: T get() = plain.defaultValue

    override suspend fun readFrom(source: BufferedSource): T {
        val encrypted = source.readByteArray()
        // Key storages throw many exception types, different on each platform; decryption never suspends.
        val decrypted = try {
            cipher.decrypt(encrypted)
        } catch (undecryptable: Exception) {
            throw CorruptionException("Can't decrypt the file", undecryptable)
        }
        return plain.readFrom(Buffer().write(decrypted))
    }

    override suspend fun writeTo(t: T, sink: BufferedSink) {
        val buffer = Buffer()
        plain.writeTo(t, buffer)
        sink.write(cipher.encrypt(buffer.readByteArray()))
    }
}
