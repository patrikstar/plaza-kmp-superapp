package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.feature.split.contract.GroupChangesResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupVersionResponse
import io.github.patrikstar.plaza.feature.split.database.SplitDao
import io.github.patrikstar.plaza.feature.split.database.SplitOutboxEntity
import io.github.patrikstar.plaza.feature.split.database.SplitOutboxKind
import io.github.patrikstar.plaza.feature.split.database.saveExpense
import io.github.patrikstar.plaza.feature.split.database.saveMembers
import io.github.patrikstar.plaza.feature.split.database.saveSettlements
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.Invitation
import io.github.patrikstar.plaza.feature.split.domain.LostChanges
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal enum class SyncState {
    /** This user's groups haven't been asked for yet. */
    NotYet,
    UpToDate,

    /** The last try failed: the server can't be reached. */
    Behind,
}

/**
 * Sends what was done on this device, then makes the database say what the server says (ADR-053).
 *
 * A group with anything left to send isn't touched: what the server has doesn't contain my change yet. Once it has been
 * sent, the answer does, together with what the others did meanwhile. So nothing has to be merged here.
 */
internal class SplitSync(
    private val dao: SplitDao,
    private val transactions: DatabaseTransactions,
    private val server: SplitServer,
    private val currentUser: CurrentUser,
) {
    /** One at a time, or an older answer could replace a newer one. */
    private val syncing = Mutex()
    private val mutableState = MutableStateFlow(SyncState.NotYet)
    private val mutableLostChanges = MutableStateFlow<LostChanges?>(null)
    private val mutableInvitations = MutableStateFlow(emptyList<Invitation>())

    val state: StateFlow<SyncState> = mutableState.asStateFlow()

    /** The last ones the user hasn't been told about. */
    val lostChanges: StateFlow<LostChanges?> = mutableLostChanges.asStateFlow()

    /** Kept in memory only: they can't be answered without the server. */
    val invitations: StateFlow<List<Invitation>> = mutableInvitations.asStateFlow()

    fun forgetLostChanges() {
        mutableLostChanges.value = null
    }

    /** For the next user. */
    fun reset() {
        mutableState.value = SyncState.NotYet
        mutableInvitations.value = emptyList()
        forgetLostChanges()
    }

    /** For the signed-in user; nothing to do when there is none. */
    suspend fun sync(): Outcome<Unit> = currentUser.id.first()?.let { sync(it) } ?: Outcome.Success(Unit)

    suspend fun sync(userId: String): Outcome<Unit> = syncing.withLock {
        val outcome = outcomeOf {
            // Asked before anything is sent: a server that doesn't have Split yet would seem to refuse every change.
            val before = server.groups().getOrThrow()
            val hasSent = sendQueued(userId)
            val known = dao.sentGroupIds()
            val current = if (hasSent) server.groups().getOrThrow() else before
            receive(userId, known, current)
            val invitations = server.invitations().getOrThrow().map { it.toDomain() }
            if (currentUser.id.first() == userId) mutableInvitations.value = invitations
        }
        mutableState.value = if (outcome is Outcome.Success) SyncState.UpToDate else SyncState.Behind
        outcome
    }

    /** In the order it was done. `false`: there was nothing. Throws at what has to wait. */
    private suspend fun sendQueued(userId: String): Boolean {
        var hasSent = false
        while (true) {
            val next = dao.nextOutgoing() ?: return hasSent
            val change = changeOf(next)
            when (val result = if (change == null) Outcome.Success(Unit) else server.send(change)) {
                is Outcome.Success -> dao.dequeue(next.position)
                is Outcome.Failure -> {
                    // Refused because the session is over: the same user may come back for their groups.
                    if (result.error.isTemporary() || currentUser.id.first() != userId) result.getOrThrow()
                    refuse(next)
                }
            }
            hasSent = true
        }
    }

    /**
     * An expense is sent once, as it is now: what it was before its last change may name people who come later in the queue.
     *
     * Not an extension of [entry]: Kotlin/Native can't compile a suspend one whose receiver has Room's `indices`.
     */
    private suspend fun changeOf(entry: SplitOutboxEntity): OutgoingChange? {
        val isOutdated =
            entry.kind == SplitOutboxKind.EXPENSE && dao.hasLaterExpenseChange(entry.itemId, entry.position)
        return if (isOutdated) null else dao.group(entry.groupId)?.toOutgoing(entry)
    }

    /** Trying again wouldn't change the answer. The group is asked for from the beginning: only the server knows it now. */
    private suspend fun refuse(entry: SplitOutboxEntity) {
        val name = dao.group(entry.groupId)?.group?.name.orEmpty()
        transactions.write {
            dao.dequeue(entry.position)
            dao.forgetVersion(entry.groupId)
        }
        mutableLostChanges.value = LostChanges(GroupId(entry.groupId), name, isGroupGone = false)
    }

    /** @param known groups that were here, with nothing left to send, before the server was asked for [current]. */
    private suspend fun receive(userId: String, known: List<String>, current: List<GroupVersionResponse>) {
        val currentIds = current.mapTo(HashSet()) { it.id }
        known.filter { it !in currentIds }.forEach { id -> writeAs(userId) { remove(id) } }
        current.forEachIndexed { index, group ->
            val position = (current.size - index).toLong()
            if (!dao.hasUnsentChanges(group.id)) receive(userId, group, position)
        }
    }

    private suspend fun remove(groupId: String) {
        val group = dao.group(groupId) ?: return
        val isLost = group.outbox.isNotEmpty() || mutableLostChanges.value?.groupId?.value == groupId
        dao.deleteGroup(groupId)
        if (isLost) mutableLostChanges.value = LostChanges(GroupId(groupId), group.group.name, isGroupGone = true)
    }

    private suspend fun receive(userId: String, group: GroupVersionResponse, position: Long) {
        val synced = dao.group(group.id)?.group?.syncedVersion ?: 0
        if (synced == group.version) {
            dao.moveGroup(group.id, position)
            return
        }
        // Lower than what was seen: the server's data is from a backup, and what is here isn't its past.
        val after = if (synced > group.version) 0 else synced
        val pages = changes(group.id, after) ?: return
        writeAs(userId) {
            // Changed here while the answer was on its way: sent first, and then asked again.
            if (!dao.hasUnsentChanges(group.id)) apply(pages, position, isWhole = after == 0L)
        }
    }

    /** All of them before any is written, so a group is never half here. `null`: I am not in it any more. */
    private suspend fun changes(groupId: String, after: Long): List<GroupChangesResponse>? {
        val pages = mutableListOf<GroupChangesResponse>()
        do {
            when (val result = server.changes(groupId, pages.lastOrNull()?.upTo ?: after)) {
                is Outcome.Success -> pages += result.value
                // The next list of groups is without it.
                is Outcome.Failure -> if (result.error.code ==
                    CommonErrorCodes.NOT_FOUND
                ) {
                    return null
                } else {
                    result.getOrThrow()
                }
            }
        } while (pages.last().hasMore)
        return pages
    }

    private suspend fun apply(pages: List<GroupChangesResponse>, position: Long, isWhole: Boolean) {
        val group = pages.last().group
        if (isWhole) {
            // In this order: expenses and settlements refer to the members.
            dao.deleteExpenses(group.id)
            dao.deleteSettlements(group.id)
            dao.deleteMembers(group.id)
        }
        val entity = group.toEntity(position, syncedVersion = pages.last().upTo)
        if (dao.updateGroup(entity) == 0) dao.insertGroup(entity)
        dao.saveMembers(group.memberEntities())
        pages.forEach { apply(group.id, it) }
    }

    private suspend fun apply(groupId: String, changes: GroupChangesResponse) {
        changes.deletedExpenses.forEach { dao.deleteExpense(groupId, it) }
        changes.deletedSettlements.forEach { dao.deleteSettlement(groupId, it) }
        changes.expenses.forEach { expense ->
            expense.bankPaymentId?.let { dao.releaseBankPayment(it, expense.id) }
            dao.saveExpense(expense.toEntity(groupId))
            dao.replaceParticipants(expense.id, expense.participantEntities())
        }
        dao.saveSettlements(changes.settlements.map { it.toEntity(groupId) })
    }

    /** Not after a sign-out: nothing of the user's session stays on the device (ADR-034). */
    private suspend fun writeAs(userId: String, block: suspend () -> Unit) = transactions.write {
        if (currentUser.id.first() == userId) block()
    }

    private fun AppError.isTemporary(): Boolean = code in temporaryErrors

    private companion object {
        /** Everything that isn't the server's own answer to the change, too: it must not be lost to a hotel's Wi-Fi. */
        val temporaryErrors = setOf(
            ClientErrorCodes.NO_CONNECTION,
            ClientErrorCodes.TIMEOUT,
            ClientErrorCodes.TLS_FAILURE,
            ClientErrorCodes.RESPONSE_MALFORMED,
            CommonErrorCodes.SERVER_UNAVAILABLE,
            CommonErrorCodes.RATE_LIMITED,
        )
    }
}
