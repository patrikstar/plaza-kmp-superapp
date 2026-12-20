package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.core.common.error.CodedError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.feature.banking.api.CardPayment
import io.github.patrikstar.plaza.feature.banking.api.CardPaymentsSource
import io.github.patrikstar.plaza.feature.banking.database.BankingDao
import io.github.patrikstar.plaza.feature.banking.database.BankingTransactionEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingTransferEntity
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankCard
import io.github.patrikstar.plaza.feature.banking.domain.BankingErrorCodes
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.domain.CardId
import io.github.patrikstar.plaza.feature.banking.domain.TransactionCursor
import io.github.patrikstar.plaza.feature.banking.domain.TransactionFilter
import io.github.patrikstar.plaza.feature.banking.domain.TransactionKind
import io.github.patrikstar.plaza.feature.banking.domain.TransactionPage
import io.github.patrikstar.plaza.feature.banking.domain.TransferRequest
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus

/**
 * The ledger in the app database (ADR-027, ADR-029). Balances are sums of transactions, computed by SQLite on every
 * read; a transfer writes its record and both ledger lines in one `IMMEDIATE` transaction, after checking the balance
 * inside it, so two transfers at once can't both spend the same money.
 *
 * Also the [CardPaymentsSource] other mini-apps read (ADR-029).
 *
 * @param timeZone read on every call: it changes when the user travels.
 */
internal class RoomBankingRepository(
    private val dao: BankingDao,
    private val transactions: DatabaseTransactions,
    private val clock: Clock,
    private val timeZone: () -> TimeZone,
    private val newId: () -> String,
) : BankingRepository, CardPaymentsSource {

    // A flag in a StateFlow (ADR-024), no lock: two first calls may both try to seed, and the DAO's transaction
    // makes the second one a no-op.
    private val isSeeded = MutableStateFlow(false)

    override fun observeAccounts(): Flow<List<BankAccount>> = afterSeeded {
        dao.observeAccounts().map { rows -> rows.map { it.toDomain() } }.distinctUntilChanged()
    }

    override fun observeCards(): Flow<List<BankCard>> = afterSeeded {
        dao.observeCards().map { cards -> cards.map { it.toDomain() } }.distinctUntilChanged()
    }

    override fun observeCard(id: CardId): Flow<BankCard?> = afterSeeded {
        dao.observeCard(id.value).map { it?.toDomain() }.distinctUntilChanged()
    }

    override suspend fun setCardFrozen(id: CardId, isFrozen: Boolean): Outcome<Unit> = outcomeOf {
        if (dao.setFrozen(id.value, isFrozen) == 0) throw NotFound("card ${id.value}")
    }

    override suspend fun transactionsPage(
        accountId: AccountId,
        filter: TransactionFilter,
        after: TransactionCursor?,
        limit: Int,
    ): Outcome<TransactionPage> = outcomeOf {
        require(limit > 0) { "A page holds at least one transaction" }
        seedIfNeeded()
        val rows = dao.transactionsPage(
            accountId = accountId.value,
            direction = filter.direction(),
            beforeOccurredAt = after?.occurredAtEpochMillis,
            beforeId = after?.id,
            limit = limit,
        )
        val account = dao.account(accountId.value) ?: throw NotFound("account ${accountId.value}")
        val zone = timeZone()
        val cardNumbers = if (rows.any { it.cardId != null }) cardNumbers() else emptyMap()
        TransactionPage(
            transactions = rows.map { it.toDomain(account.currency(), cardNumbers[it.cardId], zone) },
            // A short page is the last one: no need to ask for an empty page to find out.
            next = rows.takeIf { it.size == limit }?.last()?.let { TransactionCursor(it.occurredAt, it.id) },
        )
    }

    override fun observeHistoryChanges(accountId: AccountId): Flow<Unit> = afterSeeded {
        // The first count is the state the first pages were read in: only later ones are changes.
        dao.observeTransactionCount(accountId.value).distinctUntilChanged().drop(1).map { }
    }

    override suspend fun transfer(request: TransferRequest): Outcome<Unit> = outcomeOf {
        seedIfNeeded()
        transactions.write {
            val stored = dao.transfer(request.key.value)
            if (stored != null) {
                // A repeat (double tap, a retry after a lost answer): it's done already.
                if (!stored.matches(request)) throw Coded(BankingErrorCodes.IDEMPOTENCY_CONFLICT)
                return@write
            }
            val quote = request.quote
            if (request.from == request.to) throw Coded(BankingErrorCodes.SAME_ACCOUNT)
            val from = dao.account(request.from.value) ?: throw NotFound("account ${request.from.value}")
            val to = dao.account(request.to.value) ?: throw NotFound("account ${request.to.value}")
            if (from.currency() != quote.debit.currency || to.currency() != quote.credit.currency) {
                throw Coded(BankingErrorCodes.CURRENCY_MISMATCH)
            }
            if (dao.balance(from.id) < quote.debit.amountMinor) throw Coded(BankingErrorCodes.INSUFFICIENT_FUNDS)

            val now = clock.now().toEpochMilliseconds()
            dao.insertTransfer(
                BankingTransferEntity(
                    id = request.key.value,
                    fromAccountId = from.id,
                    toAccountId = to.id,
                    debitMinor = quote.debit.amountMinor,
                    creditMinor = quote.credit.amountMinor,
                    rateUnscaled = quote.rate?.unscaled,
                    rateScale = quote.rate?.scale,
                    occurredAt = now,
                ),
            )
            dao.insertTransactions(
                listOf(
                    transferLine(from.id, -quote.debit.amountMinor, TransactionKind.TransferOut, to.name, request, now),
                    transferLine(to.id, quote.credit.amountMinor, TransactionKind.TransferIn, from.name, request, now),
                ),
            )
        }
    }

    override fun observeCardPayments(from: LocalDate, to: LocalDate): Flow<List<CardPayment>> = afterSeeded {
        val zone = timeZone()
        dao.observeCardPayments(
            kind = TransactionKind.CardPayment.key,
            fromOccurredAt = from.atStartOfDayIn(zone).toEpochMilliseconds(),
            untilOccurredAt = to.plus(1, DateTimeUnit.DAY).atStartOfDayIn(zone).toEpochMilliseconds(),
        ).map { rows -> rows.map { it.toCardPayment(zone) } }.distinctUntilChanged()
    }

    /** [counterpart]: the other account's name, as it was then. */
    private fun transferLine(
        accountId: String,
        amountMinor: Long,
        kind: TransactionKind,
        counterpart: String,
        request: TransferRequest,
        occurredAt: Long,
    ) = BankingTransactionEntity(
        id = newId(),
        accountId = accountId,
        amountMinor = amountMinor,
        kind = kind.key,
        title = counterpart,
        categoryKey = null,
        cardId = null,
        transferId = request.key.value,
        occurredAt = occurredAt,
    )

    private suspend fun cardNumbers(): Map<String, String> = dao.cardNumbers().associate { it.id to it.number }

    private fun <T> afterSeeded(observe: () -> Flow<T>): Flow<T> = flow {
        seedIfNeeded()
        emitAll(observe())
    }

    private suspend fun seedIfNeeded() {
        if (isSeeded.value) return
        if (dao.seedCount() == 0) {
            val demo = DemoBankingData.create(now = clock.now(), timeZone = timeZone(), newId = newId)
            dao.seedIfEmpty(demo.accounts, demo.cards, demo.transactions)
        }
        isSeeded.value = true
    }

    private class NotFound(what: String) : Exception("No $what"), CodedError {
        override val code: String = CommonErrorCodes.NOT_FOUND
    }

    private class Coded(override val code: String) : Exception(code), CodedError
}

private fun TransactionFilter.direction(): Int = when (this) {
    TransactionFilter.All -> 0
    TransactionFilter.MoneyIn -> 1
    TransactionFilter.MoneyOut -> -1
}

private fun BankingTransferEntity.matches(request: TransferRequest): Boolean {
    val quote = request.quote
    return fromAccountId == request.from.value &&
        toAccountId == request.to.value &&
        debitMinor == quote.debit.amountMinor &&
        creditMinor == quote.credit.amountMinor
}
