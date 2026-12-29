package io.github.patrikstar.plaza.feature.banking.presentation.overview

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.time.CurrentTime
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.MiniAppBadge
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.rateText
import io.github.patrikstar.plaza.core.presentation.format.toUi
import io.github.patrikstar.plaza.feature.accounts.api.AccountRules
import io.github.patrikstar.plaza.feature.accounts.api.AccountsRoute
import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.feature.accounts.api.BankAccount
import io.github.patrikstar.plaza.feature.accounts.api.BankCard
import io.github.patrikstar.plaza.feature.accounts.api.BankTransaction
import io.github.patrikstar.plaza.feature.accounts.api.SavingsAccount
import io.github.patrikstar.plaza.feature.accounts.presentation.history.RecentTransaction
import io.github.patrikstar.plaza.feature.accounts.presentation.history.dayHeader
import io.github.patrikstar.plaza.feature.accounts.presentation.history.toItem
import io.github.patrikstar.plaza.feature.accounts.presentation.shortIban
import io.github.patrikstar.plaza.feature.accounts.presentation.toFace
import io.github.patrikstar.plaza.feature.auth.api.SignedInUserSource
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.OpenIdentityCheck
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.OpenProfile
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatus
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatusSource
import io.github.patrikstar.plaza.feature.loans.api.Loan
import io.github.patrikstar.plaza.feature.loans.api.LoanApplication
import io.github.patrikstar.plaza.feature.loans.api.LoanApplicationState
import io.github.patrikstar.plaza.feature.loans.api.LoanPaymentStatus
import io.github.patrikstar.plaza.feature.loans.api.LoanStatus
import io.github.patrikstar.plaza.feature.loans.api.LoansRoute
import io.github.patrikstar.plaza.feature.loans.api.LoansSource
import io.github.patrikstar.plaza.feature.loans.api.MyLoans
import io.github.patrikstar.plaza.feature.transfers.api.TransfersRoute
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.datetime.LocalDate

/**
 * The first tab (ADR-041, ADR-045): my accounts and cards (ADR-029), and the way to every mini-app. Follows every change, a
 * transfer or a frozen card shows at once. [miniApps] and [badges] are all bindings of their type in Koin, fixed at build time.
 */
public class OverviewViewModel internal constructor(
    private val accounts: AccountsSource,
    private val loans: LoansSource,
    private val identity: IdentityStatusSource,
    user: SignedInUserSource,
    miniApps: List<MiniApp>,
    badges: List<MiniAppBadge>,
    private val moneyFormatter: MoneyFormatter,
    private val today: Today,
    private val currentTime: CurrentTime,
    private val navigator: Navigator,
    private val openIdentityCheck: OpenIdentityCheck,
    private val openProfile: OpenProfile,
) : MviViewModel<OverviewUiState, OverviewIntent, OverviewEffect>(OverviewUiState()) {

    private val miniAppsById: Map<String, MiniApp> = miniApps.associateBy { it.id }

    init {
        require(miniAppsById.size == miniApps.size) { "Two mini-apps share an id: ${miniApps.map { it.id }}" }
        val items = miniApps.sortedBy { it.order }.map { MiniAppItem(it.id) }
        reduce { copy(miniApps = items, partOfDay = currentTime().partOfDay()) }
        badges.forEach(::observe)
        observeName(user)

        // Accounts are here offline, too: they don't wait for the identity.
        val identityStatus = identity.status.onStart<IdentityStatus?> { emit(null) }
        // Nor do they wait for the history.
        val recent = accounts.observeRecentTransactions(RECENT_COUNT).onStart<RecentTransactions?> { emit(null) }
        val closed = accounts.observeClosedAccounts().map { it.isNotEmpty() }.distinctUntilChanged()
        val products = combine(accounts.observeSavings(), loans.observeKnown(), closed, ::Products)
        combine(
            accounts.observeAccounts(),
            accounts.observeCards(),
            identityStatus,
            recent,
            products,
            ::toState,
        )
            .observeScreenContent(
                // The root screen: a failed load is shown inline (ADR-017 Amendment 2).
                onBack = null,
                onValue = { bank ->
                    reduce {
                        bank.copy(miniApps = this.miniApps, userName = userName, partOfDay = partOfDay)
                    }
                },
            )
    }

    override suspend fun refreshContent(): Outcome<Unit> = coroutineScope {
        val parts = listOf(
            async { accounts.refresh() },
            async { loans.refresh() },
            async { identity.refresh() },
        )
        // Whatever has come is shown; one failure is enough to say so.
        parts.awaitAll().firstOrNull { it is Outcome.Failure } ?: Outcome.Success(Unit)
    }

    override fun onIntent(intent: OverviewIntent) {
        when (intent) {
            OverviewIntent.Resumed -> reduce { copy(partOfDay = currentTime().partOfDay()) }
            is OverviewIntent.SlideClicked -> when (val slide = slide(intent.key)) {
                is OverviewSlide.Account -> openHistory(slide)
                is OverviewSlide.Card -> navigator.navigate(AccountsRoute.CardDetails(slide.face.id))
                OverviewSlide.OpenAccount -> openAccount()
                OverviewSlide.IssueCard -> navigator.navigate(AccountsRoute.IssueCard)
                null -> Unit
            }
            is OverviewIntent.AllRecentClicked -> slide(intent.key)?.let(::openHistory)
            is OverviewIntent.RecentClicked -> openRecent(intent)
            OverviewIntent.OpenAccountClicked -> openAccount()
            is OverviewIntent.SavingsClicked -> navigator.navigate(AccountsRoute.AccountHistory(intent.accountId))
            OverviewIntent.OpenSavingsClicked -> if (currentState.canOpenSavings) {
                navigator.navigate(AccountsRoute.OpenSavings)
            }
            is OverviewIntent.LoanClicked -> navigator.navigate(LoansRoute.Loan(intent.id))
            is OverviewIntent.LoanApplicationClicked -> navigator.navigate(LoansRoute.Application(intent.id))
            OverviewIntent.GetLoanClicked -> if (currentState.canGetLoan) navigator.navigate(LoansRoute.Apply)
            is OverviewIntent.TransferClicked -> if (currentState.canTransfer) {
                navigator.navigate(TransfersRoute.BetweenAccounts(intent.fromAccountId))
            }
            is OverviewIntent.SendClicked ->
                navigator.navigate(TransfersRoute.SendMoney(fromAccountId = intent.fromAccountId))
            OverviewIntent.ClosedAccountsClicked -> navigator.navigate(AccountsRoute.ClosedAccounts)
            is OverviewIntent.MiniAppClicked -> miniAppsById[intent.id]?.let { navigator.navigate(it.entryRoute) }
            OverviewIntent.ProfileClicked -> openProfile.open()
        }
    }

    private fun slide(key: String): OverviewSlide? = currentState.slides.firstOrNull { it.key == key }

    private fun openAccount() {
        // The bank has no more currencies: there is nothing to open.
        if (OverviewSlide.OpenAccount !in currentState.slides) return
        if (currentState.identity == IdentityStatus.Confirmed) {
            navigator.navigate(AccountsRoute.OpenAccount)
        } else {
            openIdentityCheck.open()
        }
    }

    private fun openHistory(slide: OverviewSlide) {
        when (slide) {
            is OverviewSlide.Account -> navigator.navigate(AccountsRoute.AccountHistory(slide.accountId))
            is OverviewSlide.Card -> navigator.navigate(AccountsRoute.AccountHistory(slide.accountId, slide.face.id))
            OverviewSlide.OpenAccount, OverviewSlide.IssueCard -> Unit
        }
    }

    private fun openRecent(intent: OverviewIntent.RecentClicked) {
        val slide = slide(intent.key) ?: return
        val recent = slide.recent?.firstOrNull { it.transaction.id == intent.transactionId } ?: return
        val paymentId = recent.transaction.paymentId
        if (paymentId != null) navigator.navigate(TransfersRoute.PaymentDetails(paymentId)) else openHistory(slide)
    }

    private fun observe(badge: MiniAppBadge) {
        badge.count
            // The screen works without the number.
            .catch { emit(0) }
            .onEach { count ->
                reduce { copy(miniApps = miniApps.map { if (it.id == badge.id) it.copy(badge = count) else it }) }
            }
            .launchIn(viewModelScope)
    }

    private fun observeName(user: SignedInUserSource) {
        user.name
            // Signing out leaves this screen: the name stays until it is gone.
            .filterNotNull()
            // The screen works without a name.
            .catch { }
            .onEach { name -> reduce { copy(userName = name) } }
            .launchIn(viewModelScope)
    }

    private fun toState(
        accounts: List<BankAccount>,
        cards: List<BankCard>,
        identity: IdentityStatus?,
        recent: RecentTransactions?,
        products: Products,
    ): OverviewUiState {
        val cardsByAccount = cards.groupBy { it.accountId }
        val today = today()
        return OverviewUiState(
            isLoading = false,
            slides = buildList {
                accounts.mapTo(this) { it.toSlide(recent?.byAccount.orEmpty()[it.id]?.toUi(today)) }
                if (AccountRules.currenciesLeft(accounts).isNotEmpty()) add(OverviewSlide.OpenAccount)
                accounts.forEach { account ->
                    cardsByAccount[account.id].orEmpty().mapTo(this) { card ->
                        OverviewSlide.Card(
                            face = card.toFace(),
                            accountId = account.id.value,
                            accountName = account.name,
                            currencyCode = account.currency.code,
                            recent = recent?.byCard.orEmpty()[card.id]?.toUi(today),
                        )
                    }
                }
                if (accounts.isNotEmpty()) add(OverviewSlide.IssueCard)
            },
            identity = identity,
            hasClosedAccounts = products.hasClosedAccounts,
            savings = products.savings.map { it.toItem() },
            canOpenSavings = AccountRules.savingsCurrenciesLeft(accounts, products.savings).isNotEmpty(),
            loans = products.loans.open.mapNotNull { it.toItem() },
            loanApplications = products.loans.openApplications.map { it.toItem() },
            canGetLoan = accounts.isNotEmpty(),
        )
    }

    private fun BankAccount.toSlide(recent: List<RecentTransaction>?) = OverviewSlide.Account(
        accountId = id.value,
        name = name,
        iban = shortIban(iban),
        balance = moneyFormatter.formatAbsolute(balance),
        currencyCode = currency.code,
        recent = recent,
    )

    private fun SavingsAccount.toItem() = SavingsItem(
        accountId = account.id.value,
        name = account.name,
        rate = rateText(rateBasisPoints),
        balance = moneyFormatter.formatAbsolute(account.balance),
    )

    /** An open loan always has a payment that isn't made. */
    private fun Loan.toItem(): LoanItem? = nextPayment?.let { next ->
        LoanItem(
            id = id.value,
            owed = moneyFormatter.formatAbsolute(owed),
            due = moneyFormatter.formatAbsolute(due ?: next.amount),
            on = next.dueOn.toUi(),
            status = when {
                status == LoanStatus.Overdue -> LoanItemStatus.Overdue
                next.status == LoanPaymentStatus.Due -> LoanItemStatus.DueToday
                else -> LoanItemStatus.OnSchedule
            },
        )
    }

    private fun LoanApplication.toItem(): LoanApplicationItem {
        val offer = state as? LoanApplicationState.Offered
        return LoanApplicationItem(id.value, moneyFormatter.formatAbsolute(offer?.amount ?: amount), offer != null)
    }

    private fun List<BankTransaction>.toUi(today: LocalDate): List<RecentTransaction> =
        map { RecentTransaction(dayHeader(it.occurredAt.date, today), it.toItem(moneyFormatter)) }

    /** What isn't in the slider. */
    private class Products(val savings: List<SavingsAccount>, val loans: MyLoans, val hasClosedAccounts: Boolean)

    private companion object {
        /** A glance, not a history: the main screen stays short. */
        const val RECENT_COUNT = 4
    }
}
