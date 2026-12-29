package io.github.patrikstar.plaza.feature.accounts.data

import io.github.patrikstar.plaza.core.common.error.CodedError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.map
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountKind
import io.github.patrikstar.plaza.feature.accounts.api.AccountRules
import io.github.patrikstar.plaza.feature.accounts.api.BankAccount
import io.github.patrikstar.plaza.feature.accounts.api.BankCard
import io.github.patrikstar.plaza.feature.accounts.api.BankTransaction
import io.github.patrikstar.plaza.feature.accounts.api.CardId
import io.github.patrikstar.plaza.feature.accounts.api.CardNetwork
import io.github.patrikstar.plaza.feature.accounts.api.CardPayment
import io.github.patrikstar.plaza.feature.accounts.api.CardPaymentsSource
import io.github.patrikstar.plaza.feature.accounts.api.SavingsAccount
import io.github.patrikstar.plaza.feature.accounts.api.TransactionCursor
import io.github.patrikstar.plaza.feature.accounts.api.TransactionFilter
import io.github.patrikstar.plaza.feature.accounts.api.TransactionId
import io.github.patrikstar.plaza.feature.accounts.api.TransactionKind
import io.github.patrikstar.plaza.feature.accounts.api.TransactionPage
import io.github.patrikstar.plaza.feature.accounts.api.TransactionQuery
import io.github.patrikstar.plaza.feature.accounts.database.AccountsDao
import io.github.patrikstar.plaza.feature.accounts.domain.AccountsErrorCodes
import io.github.patrikstar.plaza.feature.accounts.domain.AccountsRepository
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.bankCurrency
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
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
 * Also Budget's [CardPaymentsSource] (ADR-029), which never waits for the network: it shows what is here.
 *
 * @param now read whenever something changes: savings earn every day.
 * @param timeZone read on every call: it changes when the user travels.
 */
internal class RoomAccountsRepository(
    private val dao: AccountsDao,
    private val server: AccountsServer,
    private val sync: AccountsSync,
    private val now: () -> Instant,
    private val timeZone: () -> TimeZone,
) : AccountsRepository, CardPaymentsSource {

    override fun observeAccounts(): Flow<List<BankAccount>> = whenLoaded {
        dao.observeAccounts(AccountKind.Current.key)
            .map { rows -> AccountRules.inDisplayOrder(rows.map { it.toDomain(timeZone()) }) }
            .distinctUntilChanged()
    }

    override fun observeSavings(): Flow<List<SavingsAccount>> = whenLoaded {
        val kind = AccountKind.Savings.key
        combine(dao.observeAccounts(kind), dao.observeMovements(kind)) { rows, movements ->
            val byAccount = movements.groupBy { it.accountId }
            val savings = rows.map { it.toSavings(byAccount[it.id].orEmpty(), now(), timeZone()) }
            val inOrder = AccountRules.inDisplayOrder(savings.map { it.account })
            savings.sortedBy { inOrder.indexOf(it.account) }
        }.distinctUntilChanged()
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
        server.openAccount(id, name, currency, AccountKind.Current).thenShown()

    override suspend fun savingsRates(): Outcome<Map<Currency, Int>> = outcomeOf {
        server.savingsRates().getOrThrow().rates.associate { bankCurrency(it.currency) to it.rateBasisPoints }
    }

    override suspend fun openSavings(id: AccountId, name: String, currency: Currency): Outcome<Unit> =
        server.openAccount(id, name, currency, AccountKind.Savings).thenShown()

    override suspend fun closeAccount(id: AccountId): Outcome<Unit> = server.closeAccount(id).thenShown()

    override suspend fun issueCard(
        id: CardId,
        accountId: AccountId,
        network: CardNetwork,
        name: String?,
    ): Outcome<Unit> = server.issueCard(id, accountId, network, name).thenShown()

    override suspend fun setCardFrozen(id: CardId, isFrozen: Boolean): Outcome<Unit> =
        server.setCardFrozen(id, isFrozen).thenShown()

    override suspend fun closeCard(id: CardId): Outcome<Unit> = server.closeCard(id).thenShown()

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
            throw Coded(AccountsErrorCodes.CURRENCY_MISMATCH)
        }
        val zone = timeZone()
        val rows = dao.transactionsPage(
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
        val cardNumbers = if (rows.any { it.cardId != null }) cardNumbers() else emptyMap()
        TransactionPage(
            transactions = rows.map { it.toDomain(currency, cardNumbers[it.cardId], zone) },
            // A short page is the last one: no need to ask for an empty page to find out.
            next = rows.takeIf { it.size == limit }?.last()?.let { TransactionCursor(it.occurredAt, it.id) },
        )
    }

    override fun observeTransaction(id: TransactionId): Flow<BankTransaction?> = whenLoaded {
        dao.observeTransaction(id.value).distinctUntilChanged().map { row ->
            val account = row?.let { dao.account(it.accountId) } ?: return@map null
            row.toDomain(account.currency(), row.cardId?.let { cardNumbers()[it] }, timeZone())
        }
    }

    override fun observeHistoryChanges(accountId: AccountId): Flow<Unit> = whenLoaded {
        // The first version is the state the first pages were read in: only later ones are changes.
        dao.observeHistoryVersion(accountId.value).distinctUntilChanged().drop(1).map { }
    }

    override suspend fun refresh(): Outcome<Unit> = sync.refresh()

    override fun observeCardPayments(from: LocalDate, to: LocalDate): Flow<List<CardPayment>> {
        val zone = timeZone()
        return dao.observeCardPayments(
            kind = TransactionKind.CardPayment.key,
            fromOccurredAt = from.startIn(zone),
            untilOccurredAt = to.dayAfter().startIn(zone),
        ).map { rows -> rows.map { it.toCardPayment(zone) } }.distinctUntilChanged()
    }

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
