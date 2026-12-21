package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.core.common.error.CodedError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.feature.banking.api.CardPayment
import io.github.patrikstar.plaza.feature.banking.api.CardPaymentsSource
import io.github.patrikstar.plaza.feature.banking.api.IncomingPayment
import io.github.patrikstar.plaza.feature.banking.api.IncomingPayments
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPayment
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPaymentsSource
import io.github.patrikstar.plaza.feature.banking.database.BankingDao
import io.github.patrikstar.plaza.feature.banking.database.BankingPaymentEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingRecipientEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingTransactionEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingTransferEntity
import io.github.patrikstar.plaza.feature.banking.database.TransactionRow
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankCard
import io.github.patrikstar.plaza.feature.banking.domain.BankingErrorCodes
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.domain.CardId
import io.github.patrikstar.plaza.feature.banking.domain.Payment
import io.github.patrikstar.plaza.feature.banking.domain.PaymentCode
import io.github.patrikstar.plaza.feature.banking.domain.PaymentConfirmation
import io.github.patrikstar.plaza.feature.banking.domain.PaymentId
import io.github.patrikstar.plaza.feature.banking.domain.PaymentRequest
import io.github.patrikstar.plaza.feature.banking.domain.PaymentStatus
import io.github.patrikstar.plaza.feature.banking.domain.Recipient
import io.github.patrikstar.plaza.feature.banking.domain.RecipientName
import io.github.patrikstar.plaza.feature.banking.domain.TransactionCursor
import io.github.patrikstar.plaza.feature.banking.domain.TransactionFilter
import io.github.patrikstar.plaza.feature.banking.domain.TransactionKind
import io.github.patrikstar.plaza.feature.banking.domain.TransactionPage
import io.github.patrikstar.plaza.feature.banking.domain.TransactionQuery
import io.github.patrikstar.plaza.feature.banking.domain.TransferKey
import io.github.patrikstar.plaza.feature.banking.domain.TransferRequest
import kotlin.time.Clock
import kotlin.time.Duration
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
 * A payment to another person (ADR-030) is taken from the account at once and left pending; [SimulatedRecipientBank]
 * settles it later. Its one-time code, when the amount needs one, is checked here, not only by the screen.
 *
 * Also what other mini-apps read and use: [CardPaymentsSource] (ADR-029), [ReferencedPaymentsSource] and
 * [IncomingPayments] (ADR-031).
 *
 * @param timeZone read on every call: it changes when the user travels.
 * @param processingTime how long the recipient's bank takes with a new payment.
 */
internal class RoomBankingRepository(
    private val dao: BankingDao,
    private val transactions: DatabaseTransactions,
    private val clock: Clock,
    private val timeZone: () -> TimeZone,
    private val newId: () -> String,
    private val codes: PaymentCodes,
    private val processingTime: () -> Duration,
) : BankingRepository, CardPaymentsSource, ReferencedPaymentsSource, IncomingPayments {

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
        query: TransactionQuery,
        after: TransactionCursor?,
        limit: Int,
    ): Outcome<TransactionPage> = outcomeOf {
        require(limit > 0) { "A page holds at least one transaction" }
        seedIfNeeded()
        val account = dao.account(accountId.value) ?: throw NotFound("account ${accountId.value}")
        val currency = account.currency()
        val amount = query.amount
        if (listOfNotNull(amount?.from, amount?.to).any { it.currency != currency }) {
            throw Coded(BankingErrorCodes.CURRENCY_MISMATCH)
        }
        val zone = timeZone()
        val rows: List<TransactionRow> = dao.transactionsPage(
            accountId = accountId.value,
            direction = query.filter.direction(),
            text = SearchText.fold(query.text),
            fromOccurredAt = query.period?.from?.startIn(zone),
            untilOccurredAt = query.period?.to?.dayAfter()?.startIn(zone),
            minAmount = amount?.from?.amountMinor,
            maxAmount = amount?.to?.amountMinor,
            beforeOccurredAt = after?.occurredAtEpochMillis,
            beforeId = after?.id,
            limit = limit,
        )
        val cardNumbers = if (rows.any { it.transaction.cardId != null }) cardNumbers() else emptyMap()
        TransactionPage(
            transactions = rows.map { it.toDomain(currency, cardNumbers[it.transaction.cardId], zone) },
            // A short page is the last one: no need to ask for an empty page to find out.
            next = rows.takeIf {
                it.size == limit
            }?.last()?.transaction?.let { TransactionCursor(it.occurredAt, it.id) },
        )
    }

    override fun observeHistoryChanges(accountId: AccountId): Flow<Unit> = afterSeeded {
        // The first version is the state the first pages were read in: only later ones are changes.
        dao.observeHistoryVersion(accountId.value).distinctUntilChanged().drop(1).map { }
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

    override fun observeRecipients(): Flow<List<Recipient>> = afterSeeded {
        dao.observeRecipients().map { rows -> rows.mapNotNull { it.toDomain() } }.distinctUntilChanged()
    }

    override fun observePayment(id: PaymentId): Flow<Payment?> = afterSeeded {
        dao.observePayment(id.value).map { it?.toDomain(timeZone()) }.distinctUntilChanged()
    }

    override suspend fun requestPaymentCode(key: TransferKey): Outcome<PaymentCode> = outcomeOf {
        codes.issue(key.value)
    }

    override suspend fun sendPayment(request: PaymentRequest): Outcome<PaymentId> = outcomeOf {
        seedIfNeeded()
        val key = request.key.value
        // A repeat (double tap, a retry after a lost answer) needs no code again: it's done already.
        dao.payment(key)?.let { stored -> return@outcomeOf stored.repeatOf(request) }
        if (PaymentConfirmation.needsCode(request.amount)) codes.check(key, request.code)?.let { throw Coded(it) }

        val name = RecipientName.normalize(request.recipientName)
            ?: throw Coded(BankingErrorCodes.RECIPIENT_NAME_REQUIRED)
        val id = transactions.write {
            dao.payment(key)?.let { stored -> return@write stored.repeatOf(request) }
            val from = dao.account(request.from.value) ?: throw NotFound("account ${request.from.value}")
            val amount = request.amount
            if (!amount.isPositive || amount.currency != from.currency()) {
                throw Coded(BankingErrorCodes.CURRENCY_MISMATCH)
            }
            if (!request.recipientAccount.accepts(amount.currency)) throw Coded(BankingErrorCodes.RECIPIENT_CURRENCY)
            if (dao.balance(from.id) < amount.amountMinor) throw Coded(BankingErrorCodes.INSUFFICIENT_FUNDS)

            val now = clock.now()
            val kind = request.recipientAccount.kind().key
            val value = request.recipientAccount.storedValue()
            dao.insertPayment(
                BankingPaymentEntity(
                    id = key,
                    accountId = from.id,
                    recipientName = name,
                    accountKind = kind,
                    accountValue = value,
                    amountMinor = amount.amountMinor,
                    status = PaymentStatus.Pending.key,
                    rejection = null,
                    purpose = request.purpose,
                    reference = request.reference,
                    sentAt = now.toEpochMilliseconds(),
                    settlesAt = (now + processingTime()).toEpochMilliseconds(),
                    settledAt = null,
                    needsDelivery = false,
                ),
            )
            dao.insertTransactions(
                listOf(
                    BankingTransactionEntity(
                        id = newId(),
                        accountId = from.id,
                        amountMinor = -amount.amountMinor,
                        kind = TransactionKind.PaymentOut.key,
                        title = name,
                        searchText = SearchText.of(name, request.purpose),
                        categoryKey = null,
                        cardId = null,
                        transferId = null,
                        occurredAt = now.toEpochMilliseconds(),
                        paymentId = key,
                    ),
                ),
            )
            if (request.saveRecipient) keepRecipient(name, kind, value, now.toEpochMilliseconds())
            PaymentId(key)
        }
        codes.consume(key)
        id
    }

    /** One kept recipient per account: paying it again renames it and moves it to the top. */
    private suspend fun keepRecipient(name: String, kind: String, value: String, now: Long) {
        val existing = dao.recipient(kind, value)
        if (existing != null) {
            dao.touchRecipient(existing.id, name, now)
        } else {
            dao.insertRecipients(listOf(BankingRecipientEntity(newId(), name, kind, value, lastUsedAt = now)))
        }
    }

    override fun observeCardPayments(from: LocalDate, to: LocalDate): Flow<List<CardPayment>> = afterSeeded {
        val zone = timeZone()
        dao.observeCardPayments(
            kind = TransactionKind.CardPayment.key,
            fromOccurredAt = from.startIn(zone),
            untilOccurredAt = to.dayAfter().startIn(zone),
        ).map { rows -> rows.map { it.toCardPayment(zone) } }.distinctUntilChanged()
    }

    /** Adds no demo data: without any there are no such payments either, and Chat reads this from the app's start. */
    override fun observePayments(referencePrefix: String): Flow<List<ReferencedPayment>> =
        dao.observePaymentsByReference(referencePrefix)
            .map { rows -> rows.mapNotNull { it.toReferencedPayment() } }
            .distinctUntilChanged()

    override fun observeReceived(idPrefix: String): Flow<Set<String>> =
        dao.observeTransactionIds(TransactionKind.PaymentIn.key, idPrefix).map { it.toSet() }.distinctUntilChanged()

    override suspend fun receive(payment: IncomingPayment): Boolean = outcomeOf {
        seedIfNeeded()
        val currency = payment.amount.currency
        val account = dao.firstAccountIn(currency.code, currency.fractionDigits)
            ?: throw NotFound("account in ${currency.code}")
        dao.insertTransactionIfNew(
            BankingTransactionEntity(
                id = payment.id,
                accountId = account.id,
                amountMinor = payment.amount.amountMinor,
                kind = TransactionKind.PaymentIn.key,
                title = payment.senderName,
                searchText = SearchText.of(payment.senderName),
                categoryKey = null,
                cardId = null,
                transferId = null,
                occurredAt = clock.now().toEpochMilliseconds(),
            ),
        )
    } is Outcome.Success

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
        searchText = SearchText.of(counterpart),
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
            dao.seedIfEmpty(demo.accounts, demo.cards, demo.transactions, demo.recipients)
        }
        isSeeded.value = true
    }

    private class NotFound(what: String) : Exception("No $what"), CodedError {
        override val code: String = CommonErrorCodes.NOT_FOUND
    }

    private class Coded(override val code: String) : Exception(code), CodedError
}

private fun LocalDate.startIn(zone: TimeZone): Long = atStartOfDayIn(zone).toEpochMilliseconds()

private fun LocalDate.dayAfter(): LocalDate = plus(1, DateTimeUnit.DAY)

private fun TransactionFilter.direction(): Int = when (this) {
    TransactionFilter.All -> 0
    TransactionFilter.MoneyIn -> 1
    TransactionFilter.MoneyOut -> -1
}

/** The payment already sent with this key: the same one again is its id; anything else is a conflict. */
private fun BankingPaymentEntity.repeatOf(request: PaymentRequest): PaymentId {
    val isSame = accountId == request.from.value &&
        amountMinor == request.amount.amountMinor &&
        accountKind == request.recipientAccount.kind().key &&
        accountValue == request.recipientAccount.storedValue()
    if (!isSame) throw IdempotencyConflict()
    return PaymentId(id)
}

private class IdempotencyConflict : Exception(BankingErrorCodes.IDEMPOTENCY_CONFLICT), CodedError {
    override val code: String = BankingErrorCodes.IDEMPOTENCY_CONFLICT
}

private fun BankingTransferEntity.matches(request: TransferRequest): Boolean {
    val quote = request.quote
    return fromAccountId == request.from.value &&
        toAccountId == request.to.value &&
        debitMinor == quote.debit.amountMinor &&
        creditMinor == quote.credit.amountMinor
}
