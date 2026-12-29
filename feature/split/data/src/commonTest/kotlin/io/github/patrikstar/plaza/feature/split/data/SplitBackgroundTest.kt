package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.app.database.testing.inMemoryDatabase
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.feature.split.domain.NewGroup
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class SplitBackgroundTest {

    private val database = inMemoryDatabase()
    private val dao = database.splitDao()
    private val server = FakeSplitServer()
    private val currentUser = FakeCurrentUser()
    private val sync = SplitSync(dao, database.transactions(), server, currentUser)
    private val repository = RoomGroupRepository(dao, database.transactions(), sync, { Uuid.random().toString() })

    @AfterTest
    fun close() = database.close()

    @Test
    fun syncsAtTheStartAndAfterEveryChange() = runTest {
        server.addGroup("trip")
        SplitBackground(currentUser, dao, server, sync).start(backgroundScope)
        assertEquals("trip", repository.observeGroups().first().single().id.value)

        repository.createGroup(NewGroup("Hiking", Currency.EUR, emptyList())).getOrThrow()

        dao.observeOutboxSize().first { it == 0 }
        assertEquals(2, server.groups.size)
    }

    @Test
    fun triesAgainWhenTheServerIsBack() = runTest {
        server.error = offline
        SplitBackground(currentUser, dao, server, sync).start(backgroundScope)
        repository.createGroup(NewGroup("Hiking", Currency.EUR, emptyList())).getOrThrow()
        sync.state.first { it == SyncState.Behind }

        server.error = null

        dao.observeOutboxSize().first { it == 0 }
        assertEquals(1, server.groups.size)
    }

    @Test
    fun forgetsTheStateAtASignOut() = runTest {
        SplitBackground(currentUser, dao, server, sync).start(backgroundScope)
        sync.state.first { it == SyncState.UpToDate }

        currentUser.id.value = null

        sync.state.first { it == SyncState.NotYet }
    }
}
