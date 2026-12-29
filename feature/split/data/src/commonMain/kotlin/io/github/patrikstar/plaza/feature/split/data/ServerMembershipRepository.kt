package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.Invitation
import io.github.patrikstar.plaza.feature.split.domain.InvitationId
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.MembershipRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

internal class ServerMembershipRepository(
    private val server: SplitServer,
    private val sync: SplitSync,
    private val currentUser: CurrentUser,
) : MembershipRepository {

    override fun observeInvitations(): Flow<List<Invitation>> = sync.invitations

    override suspend fun accept(id: InvitationId): Outcome<Unit> = request { server.accept(id.value) }

    override suspend fun decline(id: InvitationId): Outcome<Unit> = request { server.decline(id.value) }

    override suspend fun invite(groupId: GroupId, memberId: MemberId, email: String): Outcome<Unit> =
        request { server.invite(groupId.value, memberId.value, email) }

    override suspend fun withdraw(groupId: GroupId, memberId: MemberId): Outcome<Unit> =
        request { server.withdraw(groupId.value, memberId.value) }

    override suspend fun leave(groupId: GroupId): Outcome<Unit> = request {
        val result = server.leave(groupId.value)
        // Left on another device, or the answer to the last try got lost.
        val isOut = result is Outcome.Failure && result.error.code == CommonErrorCodes.NOT_FOUND
        if (isOut) Outcome.Success(Unit) else result
    }

    /**
     * Between two syncs. Before: the server must know the member who is invited, and an expense that is sent after I have left
     * would be refused. After: the screens show the answer, also when the server has refused.
     */
    private suspend fun request(send: suspend () -> Outcome<Unit>): Outcome<Unit> = outcomeOf {
        val userId = checkNotNull(currentUser.id.first()) { "Nobody is signed in" }
        sync.sync(userId).getOrThrow()
        val result = send()
        sync.sync(userId)
        result.getOrThrow()
    }
}
