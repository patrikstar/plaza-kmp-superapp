package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.retryingForever
import io.github.patrikstar.plaza.feature.banking.contract.AccountKinds
import io.github.patrikstar.plaza.feature.banking.contract.ChangesResponse
import io.github.patrikstar.plaza.feature.banking.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.banking.contract.TransactionResponse
import io.github.patrikstar.plaza.feature.banking.database.BankingDao
import io.github.patrikstar.plaza.feature.banking.database.BankingSyncEntity
import io.github.patrikstar.plaza.feature.banking.database.saveAccounts
import io.github.patrikstar.plaza.feature.banking.database.saveCards
import io.github.patrikstar.plaza.feature.banking.database.savePayment
import io.github.patrikstar.plaza.feature.banking.database.saveTransactions
import io.github.patrikstar.plaza.feature.banking.domain.PaymentStatus
import kotlinx.coroutines.flow.first

/**
 * Makes the database say what the server says (ADR-036): asks for what changed after the version it has seen. Nothing is
 * ever written here first, so there is nothing to merge.
 *
 * Can be called by several at once: an answer to an outdated question is thrown away, and the question asked again.
 */
internal class BankingSync(
    private val dao: BankingDao,
    private val transactions: DatabaseTransactions,
    private val server: BankingServer,
    private val currentUser: CurrentUser,
) {
    /** Follows the signed-in user's bank. Never returns. */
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

    private suspend fun save(changes: ChangesResponse) {
        // Of a kind from a newer version of the bank: this app can't show it (ADR-038).
        val accounts = changes.accounts.filter { it.kind == AccountKinds.CURRENT }
        val accountIds = accounts.map { it.id }.toSet()
        val transactions = changes.transactions.filter { it.accountId in accountIds }
        val cards = changes.cards.filter { it.accountId in accountIds }
        dao.saveAccounts(accounts.mapIndexed { index, account -> account.toEntity(position = index) })
        dao.saveCards(cards.mapIndexed { index, card -> card.toEntity(position = index) })
        dao.deleteRecipients()
        dao.insertRecipients(changes.recipients.map { it.toEntity() })
        transactions.forEach { line -> line.payment?.let { save(it, line) } }
        dao.saveTransactions(transactions.map { it.toEntity() })
        dao.saveSync(BankingSyncEntity(if (changes.hasMore) changes.transactions.last().version else changes.version))
    }

    private suspend fun save(payment: PaymentResponse, line: TransactionResponse) {
        val stored = dao.payment(payment.id)
        val hasJustCompleted =
            payment.status == PaymentStatus.Completed.key && stored?.status != PaymentStatus.Completed.key
        val needsDelivery = stored?.needsDelivery == true || (hasJustCompleted && payment.reference != null)
        dao.savePayment(payment.toEntity(line.accountId, needsDelivery))
    }
}
