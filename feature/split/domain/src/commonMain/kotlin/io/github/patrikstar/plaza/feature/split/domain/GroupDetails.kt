package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.shared.kernel.Money

/**
 * Everything the group screen shows. A separate model (not more fields on [Group]): the list needs only the summary,
 * and later the details come from a separate, heavier API call.
 *
 * @property members everyone who ever was in the group, removed ones included ([Member.isRemoved]).
 * @property expenses newest first.
 * @property settlements payments recorded between members, newest first.
 */
public data class GroupDetails(
    val group: Group,
    val members: List<Member>,
    val expenses: List<Expense>,
    val settlements: List<Settlement> = emptyList(),
) {
    init {
        require(activeMembers.size == group.memberCount) {
            "Group ${group.id} declares ${group.memberCount} members, got ${activeMembers.size}"
        }
        require(members.count { it.isMe } == 1) { "Exactly one member must be me" }
        require(members.none { it.isMe && it.isRemoved }) { "I can't be removed from my own group" }
        val memberIds = members.mapTo(HashSet()) { it.id }
        require(memberIds.size == members.size) { "Duplicate member ids" }
        require(expenses.all { it.paidBy in memberIds }) { "Every expense must be paid by a group member" }
        require(expenses.all { memberIds.containsAll(it.participants) }) { "Every participant must be a group member" }
        require(expenses.all { it.amount.currency == group.currency }) { "Expenses must be in the group currency" }
        require(settlements.all { it.from in memberIds && it.to in memberIds }) { "Settlements are between members" }
        require(
            settlements.all {
                it.amount.currency == group.currency
            },
        ) { "Settlements must be in the group currency" }
    }

    /** Members who are still in the group: those offered for new expenses. */
    public val activeMembers: List<Member> get() = members.filterNot { it.isRemoved }

    /** The member with this id, removed or not. Every expense's payer is guaranteed to be found (see `init`). */
    public fun member(id: MemberId): Member = members.first { it.id == id }

    /** Every member's net balance, removed members included ([balances]). */
    public fun balances(): Map<MemberId, Money> = balances(members, expenses, group.currency, settlements)

    /** Who pays whom to settle the group ([simplifyDebts]). */
    public fun suggestedTransfers(): List<Transfer> = simplifyDebts(balances())

    private val me: Member get() = members.first { it.isMe }

    /** I own the group (ADR-053). */
    public val isMine: Boolean get() = me.isOwner

    /** The owner may remove anyone still in the group but themselves (ADR-053). */
    public fun canRemove(id: MemberId): Boolean = isMine && activeMembers.any { it.id == id && !it.isMe }

    /** Who is only a name can become somebody with an account. */
    public fun canInvite(id: MemberId): Boolean =
        activeMembers.any { it.id == id && !it.hasAccount && !it.isMe && it.invitedBy == null }

    /** Whoever sent the invitation, or the owner, may take it back. */
    public fun canWithdraw(id: MemberId): Boolean =
        activeMembers.any { it.id == id && it.invitedBy != null && (it.invitedBy == me.id || isMine) }

    /** Nobody else would see the group: it ends when I leave. */
    public val amITheLastAccount: Boolean get() = activeMembers.none { it.hasAccount && !it.isMe }

    /** Payer and participants of a new or edited expense must still be in the group. */
    public fun isActive(id: MemberId): Boolean = activeMembers.any { it.id == id }
}
