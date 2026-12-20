package io.github.patrikstar.plaza.feature.banking.presentation.testing

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankCard
import io.github.patrikstar.plaza.feature.banking.domain.BankTransaction
import io.github.patrikstar.plaza.feature.banking.domain.BankingErrorCodes
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.domain.CardExpiry
import io.github.patrikstar.plaza.feature.banking.domain.CardId
import io.github.patrikstar.plaza.feature.banking.domain.CardNetwork
import io.github.patrikstar.plaza.feature.banking.domain.CardNumber
import io.github.patrikstar.plaza.feature.banking.domain.TransactionCursor
import io.github.patrikstar.plaza.feature.banking.domain.TransactionFilter
import io.github.patrikstar.plaza.feature.banking.domain.TransactionId
import io.github.patrikstar.plaza.feature.banking.domain.TransactionKind
import io.github.patrikstar.plaza.feature.banking.domain.TransactionPage
import io.github.patrikstar.plaza.feature.banking.domain.TransferRequest
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

internal data object Home : Route

internal val TODAY = LocalDate(2026, 12, 20)

internal fun uah(minor: Long) = Money(minor, Currency.UAH)

internal fun eur(minor: Long) = Money(minor, Currency.EUR)

internal val EVERYDAY = BankAccount(AccountId("everyday"), "Everyday", "UA903052992990004149123456789", uah(10_000_00))
internal val TRAVEL = BankAccount(AccountId("travel"), "Travel", "UA373220010000026205301234567", eur(500_00))
internal val SAVINGS = BankAccount(AccountId("savings"), "Savings", "UA213223130000026007233566001", uah(0))

internal val VISA = BankCard(
    id = CardId("visa"),
    accountId = EVERYDAY.id,
    network = CardNetwork.Visa,
    number = CardNumber("4111111111111111"),
    expiry = CardExpiry(8, 2029),
    cvv = "417",
    holder = "PLAZA CUSTOMER",
    isFrozen = false,
)

internal fun transaction(
    id: String,
    amount: Money,
    at: LocalDateTime,
    kind: TransactionKind = if (amount.isPositive) TransactionKind.Income else TransactionKind.CardPayment,
    accountId: AccountId = EVERYDAY.id,
) = BankTransaction(
    id = TransactionId(id),
    accountId = accountId,
    amount = amount,
    kind = kind,
    title = "Title $id",
    categoryKey = null,
    cardLast4 = if (kind == TransactionKind.CardPayment) "1111" else null,
    occurredAt = at,
)

/** In memory; history pages are cut from [transactions] (newest first) like the real keyset pages. */
internal class FakeBankingRepository : BankingRepository {
    val accounts = MutableStateFlow(listOf(EVERYDAY, TRAVEL, SAVINGS))
    val cards = MutableStateFlow(listOf(VISA))
    val transactions = MutableStateFlow<List<BankTransaction>>(emptyList())
    val historyChanges = MutableSharedFlow<Unit>()
    val transfers = mutableListOf<TransferRequest>()
    var transferOutcome: Outcome<Unit>? = null
    var pageRequests = 0

    override fun observeAccounts(): Flow<List<BankAccount>> = accounts

    override fun observeCards(): Flow<List<BankCard>> = cards

    override fun observeCard(id: CardId): Flow<BankCard?> = cards.map { cards -> cards.firstOrNull { it.id == id } }

    override suspend fun setCardFrozen(id: CardId, isFrozen: Boolean): Outcome<Unit> {
        if (cards.value.none { it.id == id }) return Outcome.Failure(AppError(CommonErrorCodes.NOT_FOUND))
        cards.update { cards -> cards.map { if (it.id == id) it.copy(isFrozen = isFrozen) else it } }
        return Outcome.Success(Unit)
    }

    override suspend fun transactionsPage(
        accountId: AccountId,
        filter: TransactionFilter,
        after: TransactionCursor?,
        limit: Int,
    ): Outcome<TransactionPage> {
        pageRequests++
        val matching = transactions.value.filter { transaction ->
            transaction.accountId == accountId &&
                when (filter) {
                    TransactionFilter.All -> true
                    TransactionFilter.MoneyIn -> transaction.amount.isPositive
                    TransactionFilter.MoneyOut -> transaction.amount.isNegative
                }
        }
        val start = after?.let { cursor -> matching.indexOfFirst { it.id.value == cursor.id } + 1 } ?: 0
        val page = matching.drop(start).take(limit)
        val next = page.takeIf { it.size == limit }?.last()?.let { TransactionCursor(0, it.id.value) }
        return Outcome.Success(TransactionPage(page, next))
    }

    override fun observeHistoryChanges(accountId: AccountId): Flow<Unit> = historyChanges

    override suspend fun transfer(request: TransferRequest): Outcome<Unit> {
        transfers += request
        transferOutcome?.let { return it }
        if (request.quote.debit > accounts.value.first { it.id == request.from }.balance) {
            return Outcome.Failure(AppError(BankingErrorCodes.INSUFFICIENT_FUNDS))
        }
        return Outcome.Success(Unit)
    }
}

/** Stable output: real locale data differs between JVM and iOS versions. */
internal object FakeMoneyFormatter : MoneyFormatter {
    override fun formatAbsolute(money: Money): String = "${money.currency.code} ${abs(money.amountMinor)}"
}
