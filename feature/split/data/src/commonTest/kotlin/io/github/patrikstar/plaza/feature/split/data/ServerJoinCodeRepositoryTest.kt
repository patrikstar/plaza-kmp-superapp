package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.app.database.testing.inMemoryDatabase
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.feature.split.domain.FreeName
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.JoinCode
import io.github.patrikstar.plaza.feature.split.domain.JoinOffer
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.NewGroup
import io.github.patrikstar.plaza.feature.split.domain.SplitErrorCodes
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class ServerJoinCodeRepositoryTest {

    private val database = inMemoryDatabase()
    private val server = FakeSplitServer()
    private val currentUser = FakeCurrentUser()
    private val sync = SplitSync(database.splitDao(), database.transactions(), server, currentUser)
    private val groups =
        RoomGroupRepository(database.splitDao(), database.transactions(), sync, { Uuid.random().toString() })
    private val codes = ServerJoinCodeRepository(server, SyncedRequests(sync, currentUser))

    @AfterTest
    fun close() = database.close()

    @Test
    fun aGroupMadeOfflineIsSentBeforeItsCodeIsMade() = runTest {
        val id = groups.createGroup(NewGroup("Hiking", Currency.EUR, emptyList())).getOrThrow()

        val code = codes.create(id).getOrThrow()

        assertEquals(id.value, server.codes[code.value])
        codes.turnOff(id).getOrThrow()
        assertEquals(SplitErrorCodes.CODE_ENDED, assertIs<Outcome.Failure>(codes.open(code)).error.code)
    }

    @Test
    fun whoeverJoinsHasTheGroupAtOnce() = runTest {
        server.codes["secret"] = "trip"
        val code = JoinCode("secret")
        val me = FreeName(MemberId("trip-me"), "D.")
        assertEquals(JoinOffer("Trip", "Olena", 2, listOf(me), isMember = false), codes.open(code).getOrThrow())

        assertEquals(GroupId("trip"), codes.join(code, me.id).getOrThrow())

        assertEquals(listOf("join as trip-me"), server.requests)
        assertEquals(listOf("Trip"), groups.observeGroups().first().map { it.name })
    }
}
