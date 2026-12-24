package io.github.patrikstar.plaza.feature.transfers.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.retryingForever
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.transfers.contract.TransferChangesResponse
import io.github.patrikstar.plaza.feature.transfers.database.TransfersDao
import io.github.patrikstar.plaza.feature.transfers.database.TransfersSyncEntity
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentStatus
import kotlinx.coroutines.flow.first

/**
 * Makes the database say what the server says (ADR-036): asks for what changed after the version it has seen. Nothing is
 * ever written here first, so there is nothing to merge.
 *
 * Can be called by several at once: an answer to an outdated question is thrown away, and the question asked again.
 */
internal class TransfersSync(
    private val dao: TransfersDao,
    private val transactions: DatabaseTransactions,
    private val server: TransfersServer,
    private val currentUser: CurrentUser,
) {
    /** Follows the signed-in user's transfers. Never returns. */
    suspend fun run(): Nothing = retryingForever { works ->
        // A request first: it renews an expired token, and works where WebSockets are blocked.
        refresh().getOrThrow()
        server.listen {
            works()
            refresh().getOrThrow()
        }
    }

    suspend fun refresh(): Outcome<Unit> = outcomeOf {
        val userId = currentUser.id.first() ?: return@outcomeOf
        do {
            val seen = dao.syncedVersion()
            val changes = server.changes(after = seen ?: 0).getOrThrow()
            if (changes.version == seen) return@outcomeOf
            val isDone = transactions.write {
                when {
                    // Their data is erased, or about to be, and nothing may be added after that.
                    currentUser.id.first() != userId -> true
                    dao.syncedVersion() != seen -> false
                    else -> {
                        save(changes)
                        !changes.hasMore
                    }
                }
            }
        } while (!isDone)
    }

    private suspend fun save(changes: TransferChangesResponse) {
        dao.deleteRecipients()
        dao.insertRecipients(changes.recipients.map { it.toEntity() })
        changes.payments.forEach { save(it) }
        dao.savePersonTransfers(changes.personTransfers.map { it.toEntity() })
        dao.saveSync(TransfersSyncEntity(changes.version))
    }

    private suspend fun save(payment: PaymentResponse) {
        val stored = dao.payment(payment.id)
        val hasJustCompleted =
            payment.status == PaymentStatus.Completed.key && stored?.status != PaymentStatus.Completed.key
        val needsDelivery = stored?.needsDelivery == true || (hasJustCompleted && payment.reference != null)
        dao.savePayment(payment.toEntity(needsDelivery))
    }
}
