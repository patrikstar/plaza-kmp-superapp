package io.github.patrikstar.plaza.server.transfers

import io.github.patrikstar.plaza.feature.transfers.contract.MoneyRequest
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferKinds
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferStatuses
import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.UserDirectory
import io.github.patrikstar.plaza.server.common.uuid
import java.time.Clock
import java.util.UUID

/** Asking another user for money (ADR-047). Only the first answer to a request counts: paid, declined or cancelled. */
internal class MoneyRequestsService(
    private val store: TransfersStore,
    private val changes: TransferChanges,
    private val ledger: Ledger,
    private val users: UserDirectory,
    private val clock: Clock,
) {
    suspend fun ask(userId: UUID, requestId: String, request: MoneyRequest) {
        val id = uuid(requestId)
        val asked = request.validated()
        if (asked.payerId == userId) throw sameAccount()
        if (users.find(listOf(asked.payerId)).isEmpty()) throw personNotFound()
        changes.change(setOf(userId, asked.payerId)) {
            records.findShared(id)?.let { existing ->
                if (!existing.isFor(asked, userId)) throw idempotencyConflict()
                return@change
            }
            // Where the money would arrive.
            if (this@MoneyRequestsService.ledger.openAccounts(userId).none { it.currency == asked.amount.currency }) {
                throw recipientCurrency(asked.amount.currency)
            }
            val isAdded = records.addShared(
                SharedTransferRecord(
                    id = id,
                    kind = PersonTransferKinds.REQUEST,
                    payerId = asked.payerId,
                    receiverId = userId,
                    amount = asked.amount,
                    status = PersonTransferStatuses.OPEN,
                    createdAt = clock.millis(),
                    payerVersion = nextVersion(asked.payerId),
                    receiverVersion = nextVersion(userId),
                ),
            )
            if (!isAdded) throw idempotencyConflict()
            addEvent(TransferEvent(id, authorId = userId, otherId = asked.payerId, createdAt = clock.millis()))
        }
    }

    suspend fun decline(userId: UUID, requestId: String) =
        close(uuid(requestId), PersonTransferStatuses.DECLINED) { it.payerId == userId }

    suspend fun cancel(userId: UUID, requestId: String) =
        close(uuid(requestId), PersonTransferStatuses.CANCELLED) { it.receiverId == userId }

    private suspend fun close(id: UUID, status: String, isAllowed: (SharedTransferRecord) -> Boolean) {
        val found = store.transaction { findShared(id) }
            ?.takeIf { it.kind == PersonTransferKinds.REQUEST && isAllowed(it) }
            ?: throw requestNotFound()
        changes.change(setOf(found.payerId, found.receiverId)) {
            // Again, now that nobody else can answer it.
            val request = records.findShared(id) ?: throw requestNotFound()
            when (request.status) {
                PersonTransferStatuses.OPEN -> closeRequest(request, status)
                // Sent again after a lost answer.
                status -> Unit
                else -> throw requestClosed()
            }
        }
    }
}

internal fun TransferChange.closeRequest(request: SharedTransferRecord, status: String) = records.updateShared(
    request.copy(
        status = status,
        payerVersion = nextVersion(request.payerId),
        receiverVersion = nextVersion(request.receiverId),
    ),
)

private fun SharedTransferRecord.isFor(request: ValidMoneyRequest, userId: UUID): Boolean =
    kind == PersonTransferKinds.REQUEST && receiverId == userId && payerId == request.payerId &&
        amount == request.amount
