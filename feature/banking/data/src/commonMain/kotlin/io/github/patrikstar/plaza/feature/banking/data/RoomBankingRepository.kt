package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.core.common.error.CodedError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.map
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.feature.banking.api.CardPayment
import io.github.patrikstar.plaza.feature.banking.api.CardPaymentsSource
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPayment
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPaymentsSource
import io.github.patrikstar.plaza.feature.banking.database.BankingDao
import io.github.patrikstar.plaza.feature.banking.database.TransactionRow
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.AccountRules
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankCard
import io.github.patrikstar.plaza.feature.banking.domain.BankingErrorCodes
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.domain.CardId
import io.github.patrikstar.plaza.feature.banking.domain.CardNetwork
import io.github.patrikstar.plaza.feature.banking.domain.Payment
import io.github.patrikstar.plaza.feature.banking.domain.PaymentCode
import io.github.patrikstar.plaza.feature.banking.domain.PaymentId
import io.github.patrikstar.plaza.feature.banking.domain.PaymentRequest
import io.github.patrikstar.plaza.feature.banking.domain.Recipient
import io.github.patrikstar.plaza.feature.banking.domain.TransactionCursor
import io.github.patrikstar.plaza.feature.banking.domain.TransactionFilter
import io.github.patrikstar.plaza.feature.banking.domain.TransactionKind
import io.github.patrikstar.plaza.feature.banking.domain.TransactionPage
import io.github.patrikstar.plaza.feature.banking.domain.TransactionQuery
import io.github.patrikstar.plaza.feature.banking.domain.TransferRequest
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import kotlinx.coroutines.flow.Flow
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
 * The copy of the bank in the app database (ADR-027, ADR-036): reads come from Room, writes go to the [server], and
 * [sync] brings back what they changed.
 *
 * Also what other mini-apps read: [CardPaymentsSource] (ADR-029) and [ReferencedPaymentsSource] (ADR-031). Those never
 * wait for the network: they show what is here.
 *
 * @param timeZone read on every call: it changes when the user travels.
 */
internal class RoomBankingRepository(
    private val dao: BankingDao,
    private val server: BankingServer,
    private val sync: BankingSync,
    private val timeZone: () -> TimeZone,
) : BankingRepository, CardPaymentsSource, ReferencedPaymentsSource {

    override fun observeAccounts(): Flow<List<BankAccount>> = whenLoaded {
        dao.observeAccounts()
            .map { rows -> AccountRules.inDisplayOrder(rows.map { it.toDomain(timeZone()) }) }
            .distinctUntilChanged()
    }

    override fun observeClosedAccounts(): Flow<List<BankAccount>> = whenLoaded {
        dao.observeClosedAccounts().map { rows -> rows.map { it.toDomain(timeZone()) } }.distinctUntilChanged()
    }

    override fun observeCards(): Flow<List<BankCard>> = whenLoaded {
        dao.observeCards().map { cards -> cards.map { it.toDomain() } }.distinctUntilChanged()
    }

    override fun observeCard(id: CardId): Flow<BankCard?> = whenLoaded {
        dao.observeCard(id.value).map { it?.toDomain() }.distinctUntilChanged()
    }

    override suspend fun openAccount(id: AccountId, name: String, currency: Currency): Outcome<Unit> =
        server.openAccount(id, name, currency).thenShown()

    override suspend fun closeAccount(id: AccountId): Outcome<Unit> = server.closeAccount(id).thenShown()

    override suspend fun issueCard(
        id: CardId,
        accountId: AccountId,
        network: CardNetwork,
        name: String?,
    ): Outcome<Unit> = server.issueCard(id, accountId, network, name).thenShown()

    override suspend fun setCardFrozen(id: CardId, isFrozen: Boolean): Outcome<Unit> =
        server.setCardFrozen(id, isFrozen).thenShown()

    override suspend fun transactionsPage(
        accountId: AccountId,
        query: TransactionQuery,
        after: TransactionCursor?,
        limit: Int,
    ): Outcome<TransactionPage> = outcomeOf {
        require(limit > 0) { "A page holds at least one transaction" }
        val account = dao.account(accountId.value) ?: throw NotFound("account ${accountId.value}")
        val currency = account.currency()
        val amount = query.amount
        if (listOfNotNull(amount?.from, amount?.to).any { it.currency != currency }) {
            throw Coded(BankingErrorCodes.CURRENCY_MISMATCH)
        }
        val zone = timeZone()
        val rows: List<TransactionRow> = dao.transactionsPage(
            accountId = accountId.value,
            cardId = query.cardId?.value,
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

    override fun observeHistoryChanges(accountId: AccountId): Flow<Unit> = whenLoaded {
        // The first version is the state the first pages were read in: only later ones are changes.
        dao.observeHistoryVersion(accountId.value).distinctUntilChanged().drop(1).map { }
    }

    override suspend fun rate(from: Currency, to: Currency): Outcome<ExchangeRate> = server.rate(from, to)

    override suspend fun transfer(request: TransferRequest): Outcome<Unit> = server.transfer(request).thenShown()
        // An earlier try was made, and its answer lost: that transfer may not be here yet.
        .onError { if (it.code == BankingErrorCodes.IDEMPOTENCY_CONFLICT) sync.refresh() }

    override suspend fun requestPaymentCode(request: PaymentRequest): Outcome<PaymentCode> = server.requestCode(request)

    override suspend fun sendPayment(request: PaymentRequest): Outcome<PaymentId> =
        server.pay(request).thenShown().map { PaymentId(request.key.value) }

    override fun observeRecipients(): Flow<List<Recipient>> = whenLoaded {
        dao.observeRecipients().map { rows -> rows.mapNotNull { it.toDomain() } }.distinctUntilChanged()
    }

    override fun observePayment(id: PaymentId): Flow<Payment?> = flow {
        // Sent a moment ago, and the connection was lost before the copy got here.
        if (dao.payment(id.value) == null) sync.refresh()
        emitAll(dao.observePayment(id.value).map { it?.toDomain(timeZone()) }.distinctUntilChanged())
    }

    override fun observeCardPayments(from: LocalDate, to: LocalDate): Flow<List<CardPayment>> {
        val zone = timeZone()
        return dao.observeCardPayments(
            kind = TransactionKind.CardPayment.key,
            fromOccurredAt = from.startIn(zone),
            untilOccurredAt = to.dayAfter().startIn(zone),
        ).map { rows -> rows.map { it.toCardPayment(zone) } }.distinctUntilChanged()
    }

    override fun observePayments(referencePrefix: String): Flow<List<ReferencedPayment>> =
        dao.observePaymentsByReference(referencePrefix)
            .map { rows -> rows.mapNotNull { it.toReferencedPayment() } }
            .distinctUntilChanged()

    private suspend fun cardNumbers(): Map<String, String> = dao.cardNumbers().associate { it.id to it.number }

    private fun <T> whenLoaded(observe: () -> Flow<T>): Flow<T> = flow {
        if (dao.syncedVersion() == null) sync.refresh().getOrThrow()
        emitAll(observe())
    }

    /**
     * Brings the change here before the screen goes on. When only this fails the change is still made: it comes with the
     * next signal or connection.
     */
    private suspend fun Outcome<Unit>.thenShown(): Outcome<Unit> = onSuccess { sync.refresh() }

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
