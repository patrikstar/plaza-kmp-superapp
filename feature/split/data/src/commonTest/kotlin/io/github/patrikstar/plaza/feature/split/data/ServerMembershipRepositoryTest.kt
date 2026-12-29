package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.app.database.testing.inMemoryDatabase
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.feature.split.contract.InvitationResponse
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.Invitation
import io.github.patrikstar.plaza.feature.split.domain.InvitationId
import io.github.patrikstar.plaza.feature.split.domain.NewGroup
import io.github.patrikstar.plaza.feature.split.domain.SplitErrorCodes
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** Joining, inviting and leaving need the server (ADR-053). */
class ServerMembershipRepositoryTest {

    private val database = inMemoryDatabase()
    private val dao = database.splitDao()
    private val server = FakeSplitServer()
    private val currentUser = FakeCurrentUser()
    private val sync = SplitSync(dao, database.transactions(), server, currentUser)
    private val groups = RoomGroupRepository(dao, database.transactions(), sync, { Uuid.random().toString() })
    private val membership = ServerMembershipRepository(server, sync, SyncedRequests(sync, currentUser))

    @AfterTest
    fun close() = database.close()

    private suspend fun groupNames() = groups.observeGroups().first().map { it.name }

    @Test
    fun anAcceptedInvitationBringsTheGroup() = runTest {
        server.waiting += InvitationResponse("trip", "Trip", invitedBy = "Olena", memberCount = 2)
        sync.sync(FakeSplitServer.ME).getOrThrow()
        assertEquals(
            listOf(Invitation(InvitationId("trip"), "Trip", "Olena", 2)),
            membership.observeInvitations().first(),
        )

        membership.accept(InvitationId("trip")).getOrThrow()

        assertEquals(listOf("Trip"), groupNames())
        assertEquals(emptyList(), membership.observeInvitations().first())
    }

    @Test
    fun anInvitationThatWasTakenBackDisappears() = runTest {
        server.waiting += InvitationResponse("trip", "Trip", invitedBy = "Olena", memberCount = 2)
        sync.sync(FakeSplitServer.ME).getOrThrow()
        server.waiting.clear()
        server.requestError = AppError(CommonErrorCodes.NOT_FOUND)

        assertIs<Outcome.Failure>(membership.accept(InvitationId("trip")))

        assertEquals(emptyList(), membership.observeInvitations().first())
    }

    @Test
    fun aNewNameIsSentBeforeTheInvitation() = runTest {
        val id = groups.createGroup(NewGroup("Hiking", Currency.EUR, emptyList())).getOrThrow()
        val taras = groups.addMember(id, "Taras").getOrThrow()

        membership.invite(id, taras, "taras@example.com").getOrThrow()

        assertEquals(listOf("Group", "Member"), server.received.map { it::class.simpleName })
        val invited = checkNotNull(groups.observeGroupDetails(id).first())
        assertTrue(invited.canWithdraw(taras) && !invited.canInvite(taras))

        membership.withdraw(id, taras).getOrThrow()
        assertTrue(checkNotNull(groups.observeGroupDetails(id).first()).canInvite(taras))
    }

    @Test
    fun theServersRefusalIsTold() = runTest {
        val id = groups.createGroup(NewGroup("Hiking", Currency.EUR, listOf("Taras"))).getOrThrow()
        val taras = checkNotNull(groups.observeGroupDetails(id).first()).members.last().id
        server.requestError = AppError(SplitErrorCodes.PERSON_NOT_FOUND)

        val result = membership.invite(id, taras, "nobody@example.com")

        assertEquals(SplitErrorCodes.PERSON_NOT_FOUND, assertIs<Outcome.Failure>(result).error.code)
    }

    @Test
    fun nothingIsAskedForOffline() = runTest {
        server.error = offline

        assertIs<Outcome.Failure>(membership.leave(GroupId("trip")))

        assertEquals(emptyList(), server.requests)
    }

    @Test
    fun aGroupIsGoneOnceItIsLeft() = runTest {
        server.addGroup("trip")
        sync.sync(FakeSplitServer.ME).getOrThrow()

        membership.leave(GroupId("trip")).getOrThrow()
        assertEquals(emptyList(), groupNames())
        assertNull(groups.observeLostChanges().first())

        // The first answer may have been lost.
        server.requestError = AppError(CommonErrorCodes.NOT_FOUND)
        membership.leave(GroupId("trip")).getOrThrow()
    }
}
