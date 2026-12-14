package io.github.patrikstar.plaza.feature.split.domain

/**
 * Everything the group screen shows. A separate model (not more fields on [Group]): the list needs only the summary,
 * and later the details come from a separate, heavier API call.
 *
 * @property expenses newest first.
 */
public data class GroupDetails(
    val group: Group,
    val members: List<Member>,
    val expenses: List<Expense>,
) {
    init {
        require(members.size == group.memberCount) {
            "Group ${group.id} declares ${group.memberCount} members, got ${members.size}"
        }
        require(members.count { it.isMe } == 1) { "Exactly one member must be me" }
        val memberIds = members.mapTo(HashSet()) { it.id }
        require(expenses.all { it.paidBy in memberIds }) { "Every expense must be paid by a group member" }
        require(expenses.all { memberIds.containsAll(it.participants) }) { "Every participant must be a group member" }
        require(expenses.all { it.amount.currency == group.currency }) { "Expenses must be in the group currency" }
    }

    /** The member with this id. Every expense's payer is guaranteed to be found (see `init`). */
    public fun member(id: MemberId): Member = members.first { it.id == id }
}
