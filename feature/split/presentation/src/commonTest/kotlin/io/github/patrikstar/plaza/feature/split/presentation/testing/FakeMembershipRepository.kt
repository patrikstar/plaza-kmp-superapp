package io.github.patrikstar.plaza.feature.split.presentation.testing

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.Invitation
import io.github.patrikstar.plaza.feature.split.domain.InvitationId
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.MembershipRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeMembershipRepository : MembershipRepository {
    val invitations = MutableStateFlow(emptyList<Invitation>())

    /** Every call that got through, in order: "invite anna anna@example.com". */
    val calls = mutableListOf<String>()

    /** While set, every call fails. */
    var error: AppError? = null

    /** Runs before a call is answered. */
    var onCall: suspend () -> Unit = {}

    override fun observeInvitations(): Flow<List<Invitation>> = invitations

    override suspend fun accept(id: InvitationId): Outcome<Unit> = call("accept ${id.value}")

    override suspend fun decline(id: InvitationId): Outcome<Unit> = call("decline ${id.value}")

    override suspend fun invite(groupId: GroupId, memberId: MemberId, email: String): Outcome<Unit> =
        call("invite ${memberId.value} $email")

    override suspend fun withdraw(groupId: GroupId, memberId: MemberId): Outcome<Unit> =
        call("withdraw ${memberId.value}")

    override suspend fun leave(groupId: GroupId): Outcome<Unit> = call("leave ${groupId.value}")

    private suspend fun call(what: String): Outcome<Unit> {
        error?.let { return Outcome.Failure(it) }
        calls += what
        onCall()
        return Outcome.Success(Unit)
    }
}
