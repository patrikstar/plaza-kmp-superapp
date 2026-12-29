package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.Invitation
import io.github.patrikstar.plaza.feature.split.domain.InvitationId
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.MembershipRepository
import kotlinx.coroutines.flow.Flow

internal class ServerMembershipRepository(
    private val server: SplitServer,
    private val sync: SplitSync,
    private val requests: SyncedRequests,
) : MembershipRepository {

    override fun observeInvitations(): Flow<List<Invitation>> = sync.invitations

    override suspend fun accept(id: InvitationId): Outcome<Unit> = requests.send { server.accept(id.value) }

    override suspend fun decline(id: InvitationId): Outcome<Unit> = requests.send { server.decline(id.value) }

    override suspend fun invite(groupId: GroupId, memberId: MemberId, email: String): Outcome<Unit> =
        requests.send { server.invite(groupId.value, memberId.value, email) }

    override suspend fun withdraw(groupId: GroupId, memberId: MemberId): Outcome<Unit> =
        requests.send { server.withdraw(groupId.value, memberId.value) }

    override suspend fun leave(groupId: GroupId): Outcome<Unit> = requests.send {
        val result = server.leave(groupId.value)
        // Left on another device, or the answer to the last try got lost.
        val isOut = result is Outcome.Failure && result.error.code == CommonErrorCodes.NOT_FOUND
        if (isOut) Outcome.Success(Unit) else result
    }
}
