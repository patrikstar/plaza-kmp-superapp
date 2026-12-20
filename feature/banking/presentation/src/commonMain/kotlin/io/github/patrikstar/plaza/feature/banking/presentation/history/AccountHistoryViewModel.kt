package io.github.patrikstar.plaza.feature.banking.presentation.history

import androidx.lifecycle.viewModelScope
import androidx.paging.InvalidatingPagingSourceFactory
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.insertSeparators
import androidx.paging.map
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.formatSigned
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.BankTransaction
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.domain.PaymentStatus
import io.github.patrikstar.plaza.feature.banking.domain.Today
import io.github.patrikstar.plaza.feature.banking.domain.TransactionFilter
import io.github.patrikstar.plaza.feature.banking.domain.TransactionKind
import io.github.patrikstar.plaza.feature.banking.presentation.groupIban
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.payment.PaymentStatusUi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number
import org.koin.core.annotation.InjectedParam

/**
 * One account's balance and history (ADR-029). The history is Paging 3 over keyset pages: [history] loads pages as
 * the list scrolls and puts a header before each day. A new transaction (a transfer from another screen) or another
 * filter invalidates the pages, and the list reloads from the newest.
 */
public class AccountHistoryViewModel internal constructor(
    @InjectedParam private val accountId: String,
    private val repository: BankingRepository,
    private val moneyFormatter: MoneyFormatter,
    private val today: Today,
    private val navigator: Navigator,
) : MviViewModel<AccountHistoryUiState, AccountHistoryIntent, AccountHistoryEffect>(AccountHistoryUiState()) {

    private val pagingSources = InvalidatingPagingSourceFactory {
        TransactionsPagingSource(repository, AccountId(accountId), currentState.filter.toDomain())
    }

    /** Collect once per screen; survives configuration changes (cached in the ViewModel's scope). */
    public val history: Flow<PagingData<HistoryItem>> =
        Pager(PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false), pagingSourceFactory = pagingSources)
            .flow
            .map { page -> page.map { it.toItem() }.withDayHeaders(today()) }
            .cachedIn(viewModelScope)

    init {
        repository.observeAccounts()
            .map { accounts -> accounts.firstOrNull { it.id.value == accountId } to accounts.size }
            .observeScreenContent(
                onBack = { navigator.back() },
                onValue = { (account, count) ->
                    if (account == null) {
                        showNotFound()
                    } else {
                        reduce {
                            copy(
                                isLoading = false,
                                accountName = account.name,
                                iban = groupIban(account.iban),
                                balance = moneyFormatter.formatAbsolute(account.balance),
                                canTransfer = count > 1,
                            )
                        }
                    }
                },
            )
        repository.observeHistoryChanges(AccountId(accountId))
            .onEach { pagingSources.invalidate() }
            .launchIn(viewModelScope)
    }

    override fun onIntent(intent: AccountHistoryIntent) {
        when (intent) {
            is AccountHistoryIntent.FilterSelected -> if (intent.filter != currentState.filter) {
                reduce { copy(filter = intent.filter) }
                pagingSources.invalidate()
            }
            AccountHistoryIntent.TransferClicked -> if (currentState.canTransfer) {
                navigator.navigate(BankingRoute.Transfer(fromAccountId = accountId))
            }
            is AccountHistoryIntent.PaymentClicked -> navigator.navigate(BankingRoute.PaymentDetails(intent.paymentId))
            AccountHistoryIntent.BackClicked -> navigator.back()
        }
    }

    private fun BankTransaction.toItem() = Dated(
        date = occurredAt.date,
        item = HistoryItem.Transaction(
            id = id.value,
            title = title,
            kind = kind.toUi(),
            amount = moneyFormatter.formatSigned(amount),
            isIncoming = amount.isPositive,
            cardLast4 = cardLast4,
            hour = occurredAt.hour,
            minute = occurredAt.minute,
            paymentId = paymentId?.value,
            // On the debit line only: a refund line is its own story.
            paymentStatus = paymentStatus?.takeIf { kind == TransactionKind.PaymentOut }?.toUi(),
        ),
    )

    internal companion object {
        /** About two screens of rows: the next page is loading before the user reaches the end of this one. */
        const val PAGE_SIZE: Int = 30
    }
}

/** A history row with its date, so headers can be put between days. */
private class Dated(val date: LocalDate, val item: HistoryItem)

/** A header before the first transaction of every day; the list is newest first. */
private fun PagingData<Dated>.withDayHeaders(today: LocalDate): PagingData<HistoryItem> = this
    .insertSeparators { before: Dated?, after: Dated? ->
        if (after != null && after.date != before?.date) Dated(after.date, dayHeader(after.date, today)) else null
    }
    .map { it.item }

private fun dayHeader(date: LocalDate, today: LocalDate) = HistoryItem.DayHeader(
    year = date.year,
    month = date.month.number,
    day = date.day,
    isToday = date == today,
    isYesterday = date == today.minus(1, DateTimeUnit.DAY),
)

internal fun HistoryFilter.toDomain(): TransactionFilter = when (this) {
    HistoryFilter.All -> TransactionFilter.All
    HistoryFilter.MoneyIn -> TransactionFilter.MoneyIn
    HistoryFilter.MoneyOut -> TransactionFilter.MoneyOut
}

private fun TransactionKind.toUi(): TransactionKindUi = when (this) {
    TransactionKind.CardPayment -> TransactionKindUi.CardPayment
    TransactionKind.Income -> TransactionKindUi.Income
    TransactionKind.TransferIn -> TransactionKindUi.TransferIn
    TransactionKind.TransferOut -> TransactionKindUi.TransferOut
    TransactionKind.PaymentOut -> TransactionKindUi.PaymentOut
    TransactionKind.Refund -> TransactionKindUi.Refund
}

/** A rejected payment's line says so; its reason is on the payment's screen. */
private fun PaymentStatus.toUi(): PaymentStatusUi = when (this) {
    PaymentStatus.Pending -> PaymentStatusUi.Pending
    PaymentStatus.Completed -> PaymentStatusUi.Completed
    PaymentStatus.Rejected -> PaymentStatusUi.RejectedAccountClosed
}
