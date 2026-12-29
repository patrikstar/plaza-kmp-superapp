package io.github.patrikstar.plaza.server.split

import io.github.patrikstar.plaza.feature.split.contract.SplitSignal
import io.github.patrikstar.plaza.server.common.DeletedProfilesListener
import io.github.patrikstar.plaza.server.common.LiveConnections
import java.util.UUID

/**
 * Whoever deletes their profile stays in their groups as a plain name: the others' balances depend on it (ADR-053). A group
 * without any account left is deleted. Works in whatever transaction is open on the thread: [SplitRecords] do too.
 */
internal class DeletedProfilesInGroups(private val live: LiveConnections) : DeletedProfilesListener {

    override fun onDeleting(userId: UUID, name: String): Set<UUID> =
        // In one order: two people who share groups may leave at the same moment.
        (
            SplitRecords.groupIdsWith(userId) + SplitRecords.invitationsOf(userId).map {
                it.groupId
            }
            ).distinct().sortedBy(UUID::toString).flatMapTo(mutableSetOf()) { groupId ->
            SplitRecords.lockGroup(groupId)?.let { unlink(it, userId, name) }.orEmpty()
        }

    override fun announce(userIds: Set<UUID>) = userIds.forEach { live.send(it, SplitSignal.CHANGED) }

    private fun unlink(group: GroupRecord, userId: UUID, name: String): Set<UUID> {
        val others = group.accounts - userId
        if (others.isEmpty()) {
            SplitRecords.deleteGroup(group.id)
            return group.invitations.mapTo(mutableSetOf()) { it.userId }
        }
        group.invitations.filter { it.userId == userId }.forEach { SplitRecords.deleteInvitation(it.id) }
        group.members.filter { it.userId == userId }
            .forEach { SplitRecords.updateMember(it.copy(userId = null, name = name, joinedAt = null)) }
        SplitRecords.updateVersion(group.id, group.version + 1)
        return others
    }
}
