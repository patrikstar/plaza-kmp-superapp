package io.github.patrikstar.plaza.core.datastore

import kotlin.test.Test
import kotlin.test.assertEquals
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
    fun corruptedFileIsReplacedByDefault() = runTest {
        fileSystem.createDirectories("/app/datastore".toPath())
        fileSystem.write("/app/datastore/test.pb".toPath()) { write(byteArrayOf(0x0A, 0x7F, 0x01)) }

        assertEquals(Stored(), dataStore().data.first())
    }
}
