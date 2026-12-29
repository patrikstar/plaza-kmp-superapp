package io.github.patrikstar.plaza.feature.accounts.presentation.history

import androidx.lifecycle.viewModelScope
import androidx.paging.InvalidatingPagingSourceFactory
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.insertSeparators
import androidx.paging.map
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.rateText
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountKind
import io.github.patrikstar.plaza.feature.accounts.api.AccountsRoute
import io.github.patrikstar.plaza.feature.accounts.api.AmountRange
import io.github.patrikstar.plaza.feature.accounts.api.BankAccount
import io.github.patrikstar.plaza.feature.accounts.api.BankCard
import io.github.patrikstar.plaza.feature.accounts.api.CardId
import io.github.patrikstar.plaza.feature.accounts.api.DayRange
import io.github.patrikstar.plaza.feature.accounts.api.SavingsAccount
import io.github.patrikstar.plaza.feature.accounts.api.TransactionFilter
import io.github.patrikstar.plaza.feature.accounts.api.TransactionQuery
import io.github.patrikstar.plaza.feature.accounts.domain.AccountsErrorCodes
import io.github.patrikstar.plaza.feature.accounts.domain.AccountsRepository
import io.github.patrikstar.plaza.feature.accounts.presentation.groupIban
import io.github.patrikstar.plaza.feature.accounts.presentation.navigation.OpenBank
import io.github.patrikstar.plaza.feature.accounts.presentation.navigation.OpenTransfers
import io.github.patrikstar.plaza.feature.split.api.BankPaymentInSplit
import io.github.patrikstar.plaza.feature.split.api.SplitBankPaymentsSource
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import org.koin.core.annotation.InjectedParam

/**
 * One account's balance and history, or what one of its cards paid (ADR-029). The history is Paging 3 over keyset pages: [history] loads pages as
 * the list scrolls and puts a header before each day. A new transaction (a transfer from another screen) or another
 * query invalidates the pages, and the list reloads from the newest.
 *
 * The search narrows the same list: typed text waits for a pause ([SEARCH_DELAY]), everything else applies at once.
 */
public class AccountHistoryViewModel internal constructor(
    @InjectedParam route: AccountsRoute.AccountHistory,
    private val repository: AccountsRepository,
    private val moneyFormatter: MoneyFormatter,
    private val today: Today,
    private val navigator: Navigator,
    private val openTransfers: OpenTransfers,
    private val openBank: OpenBank,
    splitPayments: SplitBankPaymentsSource,
) : MviViewModel<AccountHistoryUiState, AccountHistoryIntent, AccountHistoryEffect>(AccountHistoryUiState()) {

    private val accountId = route.accountId

    /** The history without a search or a filter. */
    private val wholeHistory = TransactionQuery(cardId = route.cardId?.let(::CardId))

    /** What the pages are loaded with. A StateFlow because Paging reads it from its own coroutines (ADR-024). */
    private val query = MutableStateFlow(wholeHistory)
    private var searchJob: Job? = null
    private var account: BankAccount? = null
    private var open = OpenAccounts(emptyList(), emptyList())
    private var isClosing = false
    private val currency: Currency? get() = account?.currency

    private val pagingSources = InvalidatingPagingSourceFactory {
        TransactionsPagingSource(repository, AccountId(accountId), query.value)
    }

    /** Only marks lines: a history without the marks is better than none. */
    private val paymentsInSplit: Flow<Set<String>> = splitPayments.observeBankPayments()
        .map { payments -> payments.filterValues { it is BankPaymentInSplit.Expense }.keys }
        .distinctUntilChanged()
        .catch { emit(emptySet()) }

    /**
     * Collect once per screen; survives configuration changes (cached in the ViewModel's scope). The pages are cached before the
     * marks of Split, too: the same page can't be collected twice otherwise.
     */
    public val history: Flow<PagingData<HistoryItem>> =
        Pager(PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false), pagingSourceFactory = pagingSources)
            .flow
            .cachedIn(viewModelScope)
            .combine(paymentsInSplit) { page, inSplit ->
                page.map { Dated(it.occurredAt.date, it.toItem(moneyFormatter, it.splitPaymentId in inSplit)) }
                    .withDayHeaders(today())
            }
            .cachedIn(viewModelScope)

    init {
        val cards = wholeHistory.cardId?.let(repository::observeCard) ?: flowOf(null)
        val open = combine(repository.observeAccounts(), repository.observeSavings(), ::OpenAccounts)
        val content = combine(open, repository.observeClosedAccounts(), cards, ::Triple)
        // Together, so that a failure of either is shown, and Retry starts both again.
        merge(content, reloadChangedHistory())
            .observeScreenContent(
                onBack = { navigator.back() },
                onValue = { (open, closed, card) ->
                    val account = (open.all + closed).firstOrNull { it.id.value == accountId }
                    if (account == null || (card == null && wholeHistory.cardId != null)) {
                        showNotFound()
                    } else {
                        this.open = open
                        show(account, card)
                    }
                },
            )
    }

    private fun reloadChangedHistory(): Flow<Nothing> = repository.observeHistoryChanges(AccountId(accountId))
        // After a Retry the pages may be older than the first change it tells about.
        .onStart { emit(Unit) }
        .transform { pagingSources.invalidate() }

    override suspend fun refreshContent(): Outcome<Unit> = repository.refresh()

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
                openTransfers.transfer(fromAccountId = accountId)
            }
            AccountHistoryIntent.CloseClicked -> askToClose()
            AccountHistoryIntent.CloseConfirmed -> close()
            is AccountHistoryIntent.PaymentClicked -> openTransfers.payment(intent.paymentId)
            is AccountHistoryIntent.CardPaymentClicked ->
                navigator.navigate(AccountsRoute.CardPayment(intent.transactionId))
            AccountHistoryIntent.BackClicked -> if (currentState.isSearching) closeSearch() else navigator.back()
        }
    }

    private fun show(account: BankAccount, card: BankCard?) {
        this.account = account
        val isOpenAccount = card == null && account.closedOn == null
        val today = today()
        reduce {
            copy(
                isLoading = false,
                accountName = account.name,
                iban = if (account.kind == AccountKind.Current) groupIban(account.iban) else "",
                balance = moneyFormatter.formatAbsolute(account.balance),
                cardLast4 = card?.number?.last4,
                cardName = card?.name,
                canTransfer = isOpenAccount && open.all.size > 1,
                canClose = isOpenAccount,
                closedOn = account.closedOn?.let { dayHeader(it, today) },
                savings = open.savings.firstOrNull { it.account.id == account.id }?.let {
                    SavingsUi(
                        rate = rateText(it.rateBasisPoints),
                        earned = moneyFormatter.formatAbsolute(it.earned),
                        paidOn = dayHeader(it.paidOn, today),
                    )
                },
            )
        }
    }

    private fun askToClose() {
        val account = account?.takeIf { currentState.canClose } ?: return
        showDialog(
            when (account.kind) {
                AccountKind.Savings -> AccountHistoryDialog.ConfirmCloseSavings(
                    accountName = account.name,
                    toAccountName = open.current.firstOrNull { it.currency == account.currency }?.name.orEmpty(),
                )
                AccountKind.Current -> when {
                    // Before the money: closing the savings brings theirs here.
                    open.savings.any { it.account.currency == account.currency } -> AccountHistoryDialog.SavingsOpen
                    account.balance.isZero -> AccountHistoryDialog.ConfirmClose(account.name)
                    else -> AccountHistoryDialog.NotEmpty
                }
            },
        )
    }

    private fun close() {
        dismiss<AccountHistoryDialog.ConfirmClose>()
        dismiss<AccountHistoryDialog.ConfirmCloseSavings>()
        if (isClosing || !currentState.canClose) return
        isClosing = true
        launchWithLoading {
            try {
                repository.closeAccount(AccountId(accountId))
                    // Not only one step back: that may be a card that was closed with the account.
                    .onSuccess { openBank.open() }
                    .onError { error ->
                        when (error.code) {
                            AccountsErrorCodes.NOT_EMPTY -> showDialog(AccountHistoryDialog.NotEmpty)
                            AccountsErrorCodes.PAYMENT_PENDING -> showDialog(AccountHistoryDialog.PaymentPending)
                            AccountsErrorCodes.LOAN_OPEN -> showDialog(AccountHistoryDialog.LoanOpen)
                            AccountsErrorCodes.SAVINGS_OPEN -> showDialog(AccountHistoryDialog.SavingsOpen)
                            else -> showError(error)
                        }
                    }
            } finally {
                isClosing = false
            }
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
        applyQuery { wholeHistory.copy(filter = filter) }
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
        val from = AmountParser.parseBound(form.from, currency)
        val to = AmountParser.parseBound(form.to, currency)
        reduce {
            copy(
                amountForm = form.copy(
                    fromError = from.error,
                    toError = to.error,
                    isReversed = from.isAbove(to),
                ),
            )
        }
    }

    private fun applyAmountForm() {
        val currency = currency ?: return
        val form = currentState.amountForm?.takeIf { it.canApply } ?: return
        val from = AmountParser.parseBound(form.from, currency).money
        val to = AmountParser.parseBound(form.to, currency).money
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

    internal companion object {
        /** About two screens of rows: the next page is loading before the user reaches the end of this one. */
        const val PAGE_SIZE: Int = 30

        /** Long enough to skip the letters in between, short enough to feel immediate. */
        val SEARCH_DELAY: Duration = 300.milliseconds
    }
}

private class OpenAccounts(val current: List<BankAccount>, val savings: List<SavingsAccount>) {
    val all: List<BankAccount> get() = current + savings.map { it.account }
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

internal fun HistoryFilter.toDomain(): TransactionFilter = when (this) {
    HistoryFilter.All -> TransactionFilter.All
    HistoryFilter.MoneyIn -> TransactionFilter.MoneyIn
    HistoryFilter.MoneyOut -> TransactionFilter.MoneyOut
}
