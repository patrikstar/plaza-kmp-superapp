package io.github.patrikstar.plaza.feature.tickets.data

import androidx.datastore.core.DataStore
import io.github.patrikstar.plaza.core.datastore.DataStoreDirectory
import io.github.patrikstar.plaza.core.datastore.ProtoBufSerializer
import io.github.patrikstar.plaza.core.datastore.protoDataStore
import io.github.patrikstar.plaza.feature.tickets.data.di.TICKETS_FILE
import io.github.patrikstar.plaza.feature.tickets.domain.TicketKind
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import okio.IOException
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

class DataStoreLastTicketKindTest {
    private val fileSystem = FakeFileSystem()

    @Test
    fun trainsAreFirstUntilTheCinemaWasLookedAt() = runTest {
        val lastKind = DataStoreLastTicketKind(
            DataStoreDirectory("/app/datastore").protoDataStore(
                fileName = TICKETS_FILE,
                serializer = ProtoBufSerializer(StoredTicketKind.serializer(), StoredTicketKind()),
                scope = backgroundScope,
                fileSystem = fileSystem,
            ),
        )
        assertEquals(TicketKind.Trains, lastKind.get())
        lastKind.set(TicketKind.Cinema)
        assertEquals(TicketKind.Cinema, lastKind.get())

        // Every later version must be able to read these bytes.
        val bytes = fileSystem.read("/app/datastore/$TICKETS_FILE".toPath()) { readByteArray() }
        assertContentEquals(byteArrayOf(8, 1), bytes)
    }

    @Test
    fun aFullDiskIsNoReasonToFail() = runTest {
        val lastKind = DataStoreLastTicketKind(
            object : DataStore<StoredTicketKind> {
                override val data = flowOf(StoredTicketKind())

                override suspend fun updateData(transform: suspend (t: StoredTicketKind) -> StoredTicketKind) =
                    throw IOException("No space left")
            },
        )
        lastKind.set(TicketKind.Cinema)
        assertEquals(TicketKind.Trains, lastKind.get())
    }
}
