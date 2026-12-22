package io.github.patrikstar.plaza.feature.banking.presentation.history

import androidx.lifecycle.viewModelScope
import androidx.paging.InvalidatingPagingSourceFactory
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.insertSeparators
import androidx.paging.map
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.formatSigned
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.AmountRange
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankTransaction
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.domain.DayRange
import io.github.patrikstar.plaza.feature.banking.domain.PaymentStatus
import io.github.patrikstar.plaza.feature.banking.domain.TransactionFilter
import io.github.patrikstar.plaza.feature.banking.domain.TransactionKind
import io.github.patrikstar.plaza.feature.banking.domain.TransactionQuery
import io.github.patrikstar.plaza.feature.banking.presentation.groupIban
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.payment.PaymentStatusUi
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number
import org.koin.core.annotation.InjectedParam

/**
 * One account's balance and history (ADR-029). The history is Paging 3 over keyset pages: [history] loads pages as
 * the list scrolls and puts a header before each day. A new transaction (a transfer from another screen) or another
 * query invalidates the pages, and the list reloads from the newest.
 *
 * The search narrows the same list: typed text waits for a pause ([SEARCH_DELAY]), everything else applies at once.
 */
public class AccountHistoryViewModel internal constructor(
    @InjectedParam private val accountId: String,
    private val repository: BankingRepository,
    private val moneyFormatter: MoneyFormatter,
    private val today: Today,
    private val navigator: Navigator,
) : MviViewModel<AccountHistoryUiState, AccountHistoryIntent, AccountHistoryEffect>(AccountHistoryUiState()) {

    /** What the pages are loaded with. A StateFlow because Paging reads it from its own coroutines (ADR-024). */
    private val query = MutableStateFlow(TransactionQuery())
    private var searchJob: Job? = null
    private var currency: Currency? = null

    private val pagingSources = InvalidatingPagingSourceFactory {
        TransactionsPagingSource(repository, AccountId(accountId), query.value)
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
                        show(account, canTransfer = count > 1)
                    }
                },
            )
        repository.observeHistoryChanges(AccountId(accountId))
            .onEach { pagingSources.invalidate() }
            .launchIn(viewModelScope)
    }

    override fun onIntent(intent: AccountHistoryIntent) {
        when (intent) {
            is AccountHistoryIntent.FilterSelected -> {
                reduce { copy(filter = intent.filter) }
                applyQuery { copy(filter = intent.filter.toDomain()) }
            }
            AccountHistoryIntent.SearchClicked -> reduce { copy(isSearching = true) }
            is AccountHistoryIntent.SearchTextChanged -> search(intent.text)
            is AccountHistoryIntent.PeriodSelected -> setPeriod(
                DayRange(LocalDate.fromEpochDays(intent.fromEpochDay), LocalDate.fromEpochDays(intent.toEpochDay)),
            )
            AccountHistoryIntent.PeriodCleared -> setPeriod(null)
            AccountHistoryIntent.AmountClicked -> openAmountForm()
            is AccountHistoryIntent.AmountFromChanged -> updateAmountForm { copy(from = intent.text) }
            is AccountHistoryIntent.AmountToChanged -> updateAmountForm { copy(to = intent.text) }
            AccountHistoryIntent.AmountApplied -> applyAmountForm()
            AccountHistoryIntent.AmountCleared -> setAmount(null)
            AccountHistoryIntent.AmountDismissed -> reduce { copy(amountForm = null) }
            AccountHistoryIntent.TransferClicked -> if (currentState.canTransfer) {
                navigator.navigate(BankingRoute.Transfer(fromAccountId = accountId))
            }
            is AccountHistoryIntent.PaymentClicked -> navigator.navigate(BankingRoute.PaymentDetails(intent.paymentId))
            AccountHistoryIntent.BackClicked -> if (currentState.isSearching) closeSearch() else navigator.back()
        }
    }

    private fun show(account: BankAccount, canTransfer: Boolean) {
        currency = account.currency
        reduce {
            copy(
                isLoading = false,
                accountName = account.name,
                iban = groupIban(account.iban),
                balance = moneyFormatter.formatAbsolute(account.balance),
                canTransfer = canTransfer,
            )
        }
    }

    private fun search(text: String) {
        reduce { copy(searchText = text) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(SEARCH_DELAY)
            applyQuery { copy(text = text.trim()) }
        }
    }

    private fun closeSearch() {
        searchJob?.cancel()
        reduce { copy(isSearching = false, searchText = "", period = null, amountRange = null, amountForm = null) }
        applyQuery { TransactionQuery(filter = filter) }
    }

    private fun setPeriod(period: DayRange?) {
        reduce { copy(period = period?.let { PeriodUi(it.from.toUi(), it.to.toUi()) }) }
        applyQuery { copy(period = period) }
    }

    /** Opens with the range in use, so it can be corrected. */
    private fun openAmountForm() {
        val currency = currency ?: return
        val range = query.value.amount
        reduce {
            copy(
                amountForm = AmountFormUi(
                    from = range?.from?.let(AmountParser::toInput).orEmpty(),
                    to = range?.to?.let(AmountParser::toInput).orEmpty(),
                    currencyCode = currency.code,
                ),
            )
        }
    }

    private fun updateAmountForm(change: AmountFormUi.() -> AmountFormUi) {
        val currency = currency ?: return
        val form = currentState.amountForm?.change() ?: return
        val from = parseBound(form.from, currency)
        val to = parseBound(form.to, currency)
        reduce {
            copy(
                amountForm = form.copy(
                    fromError = from.error,
                    toError = to.error,
                    isReversed = from.money != null && to.money != null && from.money > to.money,
                ),
            )
        }
    }

    private fun applyAmountForm() {
        val currency = currency ?: return
        val form = currentState.amountForm?.takeIf { it.canApply } ?: return
        val from = parseBound(form.from, currency).money
        val to = parseBound(form.to, currency).money
        setAmount(if (from == null && to == null) null else AmountRange(from, to))
    }

    private fun setAmount(range: AmountRange?) {
        reduce {
            copy(
                amountForm = null,
                amountRange = range?.let {
                    AmountRangeUi(
                        from = it.from?.let(moneyFormatter::formatAbsolute),
                        to = it.to?.let(moneyFormatter::formatAbsolute),
                    )
                },
            )
        }
        applyQuery { copy(amount = range) }
    }

    /** Reloads the list only when the query really changed: selecting the same chip again keeps it in place. */
    private fun applyQuery(change: TransactionQuery.() -> TransactionQuery) {
        val changed = query.value.change()
        if (changed == query.value) return
        query.value = changed
        pagingSources.invalidate()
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

        /** Long enough to skip the letters in between, short enough to feel immediate. */
        val SEARCH_DELAY: Duration = 300.milliseconds
    }
}

/** One end of the amount range: at most one of the two is set; neither when the field is empty (an open end). */
private class AmountBound(val money: Money? = null, val error: AmountInputError? = null)

private fun parseBound(text: String, currency: Currency): AmountBound =
    when (val parsed = AmountParser.parse(text, currency)) {
        is AmountParseResult.Valid -> AmountBound(money = parsed.money)
        is AmountParseResult.Invalid -> AmountBound(error = parsed.error.takeIf { it != AmountInputError.Required })
    }

private fun LocalDate.toUi() = DayUi(epochDay = toEpochDays(), year = year, month = month.number, day = day)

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
    TransactionKind.WelcomeBonus -> TransactionKindUi.WelcomeBonus
    TransactionKind.TransferIn -> TransactionKindUi.TransferIn
    TransactionKind.TransferOut -> TransactionKindUi.TransferOut
    TransactionKind.PaymentOut -> TransactionKindUi.PaymentOut
    TransactionKind.PaymentIn -> TransactionKindUi.PaymentIn
    TransactionKind.Refund -> TransactionKindUi.Refund
}

/** A rejected payment's line says so; its reason is on the payment's screen. */
private fun PaymentStatus.toUi(): PaymentStatusUi = when (this) {
    PaymentStatus.Pending -> PaymentStatusUi.Pending
    PaymentStatus.Completed -> PaymentStatusUi.Completed
    PaymentStatus.Rejected -> PaymentStatusUi.RejectedAccountClosed
}
