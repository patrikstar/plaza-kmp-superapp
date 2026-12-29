package io.github.patrikstar.plaza.server.split

import java.util.UUID

/**
 * @property members in the order they were added, removed ones included.
 * @property invitations those that wait for an answer.
 */
internal class GroupRecord(
    val id: UUID,
    val name: String,
    val currencyCode: String,
    val version: Long,
    val members: List<MemberRecord>,
    val invitations: List<InvitationRecord>,
) {
    /** Everybody who sees the group. */
    val accounts: Set<UUID> get() = members.filter { it.seesGroup }.mapNotNullTo(mutableSetOf()) { it.userId }

    /** The account that joined first: the group is never without one, or it is deleted. */
    val owner: MemberRecord get() = members.filter { it.seesGroup }.minBy { checkNotNull(it.joinedAt) }

    /** Those that [userId] could become: names that nobody else is, or was invited to be. */
    fun freeNamesFor(userId: UUID): List<MemberRecord> = members.filter { member ->
        member.userId == null &&
            !member.isRemoved &&
            invitations.none { it.memberId == member.id && it.userId != userId }
    }

    /** `null` when [userId] doesn't see the group. */
    fun memberOf(userId: UUID): MemberRecord? = members.firstOrNull { it.userId == userId && it.seesGroup }

    /** Who [userId] was before they left or were removed. */
    fun formerMemberOf(userId: UUID): MemberRecord? = members.firstOrNull { it.userId == userId && it.isRemoved }

    fun hasMember(id: UUID): Boolean = members.any { it.id == id }
}

/** @property joinedAt when the account was linked; `null` for a plain name. */
internal data class MemberRecord(
    val id: UUID,
    val userId: UUID?,
    val name: String,
    val isRemoved: Boolean,
    val position: Long,
    val joinedAt: Long?,
) {
    val seesGroup: Boolean get() = userId != null && !isRemoved
}

/**
 * @property memberId who the invited person would be.
 * @property invitedBy a member.
 */
internal data class InvitationRecord(
    val id: UUID,
    val groupId: UUID,
    val memberId: UUID,
    val userId: UUID,
    val invitedBy: UUID,
    val createdAt: Long,
)

/** @property createdBy a member. */
internal data class JoinCodeRecord(val hash: String, val groupId: UUID, val createdBy: UUID, val expiresAt: Long)

internal data class ExpenseRecord(
    val id: UUID,
    val groupId: UUID,
    val details: ExpenseDetails,
    val position: Long,
    val version: Long,
    val isDeleted: Boolean = false,
    val changedBy: UUID? = null,
    val changedAt: Long? = null,
    val bankPayment: BankPayment? = null,
)

/** What a member says about an expense. */
internal data class ExpenseDetails(
    val title: String,
    val amountMinor: Long,
    val paidBy: UUID,
    val split: SplitRecord,
)

/** @property kind one of `SplitKinds`. */
internal data class SplitRecord(val kind: String, val participants: List<ParticipantRecord>)

internal data class ParticipantRecord(val memberId: UUID, val value: Long?)

/** @property userId whose bank it is. */
internal data class BankPayment(val userId: UUID, val id: String)

internal data class SettlementRecord(
    val id: UUID,
    val groupId: UUID,
    val from: UUID,
    val to: UUID,
    val amountMinor: Long,
    val isBankPayment: Boolean,
    val position: Long,
    val version: Long,
    val isDeleted: Boolean = false,
)
