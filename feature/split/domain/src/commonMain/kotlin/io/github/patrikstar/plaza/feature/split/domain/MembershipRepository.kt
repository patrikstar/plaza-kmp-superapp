package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlinx.coroutines.flow.Flow

/**
 * How people with an account get into groups and out of them (ADR-053). Unlike everything in [GroupRepository] it needs the
 * server: a call fails when it can't be reached, and nothing is done later. What I did before is sent first.
 */
public interface MembershipRepository {
    /** The newest first; empty until the server was asked. */
    public fun observeInvitations(): Flow<List<Invitation>>

    /** Fails with `NOT_FOUND` when it was taken back. */
    public suspend fun accept(id: InvitationId): Outcome<Unit>

    /** As [accept]. The member stays in the group, as a name. */
    public suspend fun decline(id: InvitationId): Outcome<Unit>

    /**
     * Asks whoever has [email] to become [memberId], who is only a name so far. Fails with
     * [SplitErrorCodes.PERSON_NOT_FOUND], [SplitErrorCodes.PERSON_IN_GROUP] or [SplitErrorCodes.MEMBER_TAKEN].
     */
    public suspend fun invite(groupId: GroupId, memberId: MemberId, email: String): Outcome<Unit>

    /** Takes the invitation of [memberId] back ([GroupDetails.canWithdraw]). */
    public suspend fun withdraw(groupId: GroupId, memberId: MemberId): Outcome<Unit>

    /** My shares stay. The group is gone from this device, and for good when nobody else in it has an account. */
    public suspend fun leave(groupId: GroupId): Outcome<Unit>
}
