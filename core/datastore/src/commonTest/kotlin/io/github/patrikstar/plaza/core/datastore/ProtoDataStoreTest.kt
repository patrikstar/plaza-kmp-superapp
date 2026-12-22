package io.github.patrikstar.plaza.core.datastore

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber
import okio.Buffer
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

@OptIn(ExperimentalSerializationApi::class)
class ProtoDataStoreTest {

    @Serializable
    data class Stored(
        @ProtoNumber(1) val name: String = "",
        @ProtoNumber(2) val count: Int = 0,
    )

    private val fileSystem = FakeFileSystem()
    private val directory = DataStoreDirectory("/app/datastore")
    private val serializer = ProtoBufSerializer(Stored.serializer(), defaultValue = Stored())

    private fun TestScope.dataStore() =
        directory.protoDataStore("test.pb", serializer, scope = backgroundScope, fileSystem = fileSystem)

    @Test
    fun missingFileGivesDefault() = runTest {
        assertEquals(Stored(), dataStore().data.first())
    }

    @Test
    fun writtenValueLandsInTheFile() = runTest {
        dataStore().updateData { Stored(name = "Plaza", count = 3) }

        // Read the file itself, as the next app start would.
        val bytes = fileSystem.read("/app/datastore/test.pb".toPath()) { readByteArray() }
        val reopened = serializer.readFrom(Buffer().write(bytes))

        assertEquals(Stored(name = "Plaza", count = 3), reopened)
    }

    @Test
    fun encryptedFileDoesNotShowTheValue() = runTest {
        encryptedDataStore().updateData { Stored(name = "secret") }

        val bytes = fileSystem.read("/app/datastore/test.pb".toPath()) { readByteArray() }

        assertFalse("secret" in bytes.decodeToString())
        assertEquals(Stored(name = "secret"), serializer.encrypted(ReversingCipher).readFrom(Buffer().write(bytes)))
    }

    /** What a version without encryption left behind. */
    @Test
    fun fileThatCannotBeDecryptedIsReplacedByDefault() = runTest {
        fileSystem.createDirectories("/app/datastore".toPath())
        fileSystem.write("/app/datastore/test.pb".toPath()) { serializer.writeTo(Stored(name = "plain"), this) }

        assertEquals(Stored(), encryptedDataStore().data.first())
    }

    private fun TestScope.encryptedDataStore() = directory.protoDataStore(
        "test.pb",
        serializer.encrypted(ReversingCipher),
        scope = backgroundScope,
        fileSystem = fileSystem,
    )

    /** Not a cipher, but like one it hides the text and notices bytes it didn't write. */
    private object ReversingCipher : FileCipher {
        private const val MARK: Byte = 42

        override fun encrypt(plain: ByteArray): ByteArray = byteArrayOf(MARK) + plain.reversedArray()

        override fun decrypt(encrypted: ByteArray): ByteArray {
            check(encrypted.firstOrNull() == MARK) { "Not encrypted" }
            return encrypted.drop(1).toByteArray().reversedArray()
        }
    }

    @Test
    fun corruptedFileIsReplacedByDefault() = runTest {
        fileSystem.createDirectories("/app/datastore".toPath())
        fileSystem.write("/app/datastore/test.pb".toPath()) { write(byteArrayOf(0x0A, 0x7F, 0x01)) }

        assertEquals(Stored(), dataStore().data.first())
    }
}
