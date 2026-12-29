package io.github.patrikstar.plaza.feature.split.contract

import kotlinx.serialization.Serializable

/** @property groups the one I joined last comes first. */
@Serializable
public data class GroupsResponse(val groups: List<GroupVersionResponse>)

/** @property version compare it with the one the app has seen. */
@Serializable
public data class GroupVersionResponse(val id: String, val version: Long)

/**
 * @property currency one of [SplitRules.CURRENCIES].
 * @property myMemberId the id that I get in this group; my name comes from my profile.
 */
@Serializable
public data class GroupRequest(val name: String, val currency: String, val myMemberId: String)

@Serializable
public data class MemberRequest(val name: String)

@Serializable
public data class InvitationRequest(val email: String)

/** @property invitations the newest first. */
@Serializable
public data class InvitationsResponse(val invitations: List<InvitationResponse>)

/**
 * No more than is needed to decide: the expenses are for members.
 *
 * @property invitedBy a name.
 * @property memberCount without the removed ones.
 */
@Serializable
public data class InvitationResponse(
    val id: String,
    val groupName: String,
    val invitedBy: String,
    val memberCount: Int,
)

/**
 * @property changeId a UUID made with every change the user makes, and the same whenever that change is sent again. A repeated
 *   one is ignored, so it can't undo what somebody else has changed since.
 * @property bankPaymentId for a new expense made from a payment of my bank (ADR-054). Nobody else gets it, and a later change
 *   leaves it as it is.
 */
@Serializable
public data class ExpenseRequest(
    val changeId: String,
    val title: String,
    val amountMinor: Long,
    val paidBy: String,
    val split: SplitDto,
    val bankPaymentId: String? = null,
)

/**
 * @property kind one of [SplitKinds].
 * @property participants not empty; their order is kept.
 */
@Serializable
public data class SplitDto(val kind: String, val participants: List<ParticipantDto>)

/** @property value what [SplitKinds] says. */
@Serializable
public data class ParticipantDto(val memberId: String, val value: Long? = null)

/** @property isBankPayment the money was sent through the bank, and the settlement has the payment's id (ADR-030). */
@Serializable
public data class SettlementRequest(
    val from: String,
    val to: String,
    val amountMinor: Long,
    val isBankPayment: Boolean = false,
)

/**
 * @property group as it is now, always complete.
 * @property expenses new and changed ones.
 * @property deletedExpenses ids.
 * @property deletedSettlements ids.
 * @property upTo the version the app has after this answer: ask for what comes after it.
 * @property hasMore there is more to ask for right now.
 */
@Serializable
public data class GroupChangesResponse(
    val group: GroupResponse,
    val expenses: List<ExpenseResponse>,
    val deletedExpenses: List<String>,
    val settlements: List<SettlementResponse>,
    val deletedSettlements: List<String>,
    val upTo: Long,
    val hasMore: Boolean,
)

/**
 * @property ownerId the member who may remove others.
 * @property myMemberId which of [members] I am.
 * @property members as they were added, removed ones included.
 */
@Serializable
public data class GroupResponse(
    val id: String,
    val name: String,
    val currency: String,
    val ownerId: String,
    val myMemberId: String,
    val members: List<MemberResponse>,
)

/**
 * @property hasAccount somebody with a Plaza account, and the name is from their profile.
 * @property invitedBy the member who has asked somebody to become this one; `null` when nobody has, or it was answered.
 */
@Serializable
public data class MemberResponse(
    val id: String,
    val name: String,
    val hasAccount: Boolean,
    val isRemoved: Boolean,
    val invitedBy: String? = null,
)

/**
 * @property position a higher one was added later.
 * @property changedBy the member who changed it last; `null` while it is as it was added.
 * @property changedAt when they did, epoch milliseconds.
 * @property bankPaymentId only for the person who made the expense.
 */
@Serializable
public data class ExpenseResponse(
    val id: String,
    val title: String,
    val amountMinor: Long,
    val paidBy: String,
    val split: SplitDto,
    val position: Long,
    val changedBy: String? = null,
    val changedAt: Long? = null,
    val bankPaymentId: String? = null,
)

/** @property position a higher one was added later. */
@Serializable
public data class SettlementResponse(
    val id: String,
    val from: String,
    val to: String,
    val amountMinor: Long,
    val isBankPayment: Boolean,
    val position: Long,
)

/** Values of [SplitDto.kind], and what [ParticipantDto.value] is for each. */
public object SplitKinds {
    /** No value. */
    public const val EQUAL: String = "equal"

    /** Minor units, positive; they add up to the amount. */
    public const val EXACT: String = "exact"

    /** Whole shares, up to [SplitRules.MAX_SHARES]. */
    public const val SHARES: String = "shares"

    /** Basis points, positive; they add up to [SplitRules.FULL_BASIS_POINTS]. */
    public const val PERCENT: String = "percent"
}

/** What happens to the shares of a member who is removed (ADR-020). */
public object RemovedShares {
    public const val KEEP: String = "keep"

    /** The others in each expense take them over. An expense that only the removed member shares stays as it is. */
    public const val REDISTRIBUTE: String = "redistribute"
}
