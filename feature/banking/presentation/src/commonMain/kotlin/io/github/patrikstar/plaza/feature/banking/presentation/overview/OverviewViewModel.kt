package io.github.patrikstar.plaza.feature.banking.presentation.overview

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.time.CurrentTime
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.MiniAppBadge
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.auth.api.SignedInUserSource
import io.github.patrikstar.plaza.feature.banking.domain.AccountRules
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankCard
import io.github.patrikstar.plaza.feature.banking.domain.BankTransaction
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.presentation.history.dayHeader
import io.github.patrikstar.plaza.feature.banking.presentation.history.toItem
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.OpenIdentityCheck
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.OpenSettings
import io.github.patrikstar.plaza.feature.banking.presentation.shortIban
import io.github.patrikstar.plaza.feature.banking.presentation.toFace
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatus
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatusSource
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
 * The app's main screen (ADR-041): my accounts and cards (ADR-029), and the way to every mini-app. Follows every change, a
 * transfer or a frozen card shows at once. [miniApps] are all `MiniApp` bindings in Koin, fixed at build time.
 */
public class OverviewViewModel internal constructor(
    repository: BankingRepository,
    identity: IdentityStatusSource,
    user: SignedInUserSource,
    miniApps: List<MiniApp>,
    badges: List<MiniAppBadge>,
    private val moneyFormatter: MoneyFormatter,
    private val today: Today,
    private val currentTime: CurrentTime,
    private val navigator: Navigator,
    private val openIdentityCheck: OpenIdentityCheck,
    private val openSettings: OpenSettings,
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
        val recent = repository.observeRecentTransactions(RECENT_COUNT).onStart<RecentTransactions?> { emit(null) }
        val closed = repository.observeClosedAccounts().map { it.isNotEmpty() }.distinctUntilChanged()
        combine(
            repository.observeAccounts(),
            repository.observeCards(),
            identityStatus,
            recent,
            closed,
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

    override fun onIntent(intent: OverviewIntent) {
        when (intent) {
            OverviewIntent.Resumed -> reduce { copy(partOfDay = currentTime().partOfDay()) }
            is OverviewIntent.SlideClicked -> when (val slide = slide(intent.key)) {
                is OverviewSlide.Account -> openHistory(slide)
                is OverviewSlide.Card -> navigator.navigate(BankingRoute.CardDetails(slide.face.id))
                OverviewSlide.OpenAccount -> openAccount()
                OverviewSlide.IssueCard -> navigator.navigate(BankingRoute.IssueCard)
                null -> Unit
            }
            is OverviewIntent.AllRecentClicked -> slide(intent.key)?.let(::openHistory)
            is OverviewIntent.RecentClicked -> openRecent(intent)
            OverviewIntent.OpenAccountClicked -> openAccount()
            is OverviewIntent.TransferClicked -> if (currentState.canTransfer) {
                navigator.navigate(BankingRoute.Transfer(intent.fromAccountId))
            }
            is OverviewIntent.SendClicked ->
                navigator.navigate(BankingRoute.SendMoney(fromAccountId = intent.fromAccountId))
            OverviewIntent.ClosedAccountsClicked -> navigator.navigate(BankingRoute.ClosedAccounts)
            is OverviewIntent.MiniAppClicked -> miniAppsById[intent.id]?.let { navigator.navigate(it.entryRoute) }
            OverviewIntent.SettingsClicked -> openSettings.open()
        }
    }

    private fun slide(key: String): OverviewSlide? = currentState.slides.firstOrNull { it.key == key }

    private fun openAccount() {
        // The bank has no more currencies: there is nothing to open.
        if (OverviewSlide.OpenAccount !in currentState.slides) return
        if (currentState.identity == IdentityStatus.Confirmed) {
            navigator.navigate(BankingRoute.OpenAccount)
        } else {
            openIdentityCheck.open()
        }
    }

    private fun openHistory(slide: OverviewSlide) {
        when (slide) {
            is OverviewSlide.Account -> navigator.navigate(BankingRoute.AccountHistory(slide.accountId))
            is OverviewSlide.Card -> navigator.navigate(BankingRoute.AccountHistory(slide.accountId, slide.face.id))
            OverviewSlide.OpenAccount, OverviewSlide.IssueCard -> Unit
        }
    }

    private fun openRecent(intent: OverviewIntent.RecentClicked) {
        val slide = slide(intent.key) ?: return
        val recent = slide.recent?.firstOrNull { it.transaction.id == intent.transactionId } ?: return
        val paymentId = recent.transaction.paymentId
        if (paymentId != null) navigator.navigate(BankingRoute.PaymentDetails(paymentId)) else openHistory(slide)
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

    private fun observe(badge: MiniAppBadge) {
        badge.count
            // The screen works without a number; the mini-app itself shows what is wrong.
            .catch { emit(0) }
            .onEach { count ->
                reduce { copy(miniApps = miniApps.map { if (it.id == badge.id) it.copy(badge = count) else it }) }
            }
            .launchIn(viewModelScope)
    }

    private fun toState(
        accounts: List<BankAccount>,
        cards: List<BankCard>,
        identity: IdentityStatus?,
        recent: RecentTransactions?,
        hasClosedAccounts: Boolean,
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
            hasClosedAccounts = hasClosedAccounts,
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

    private fun List<BankTransaction>.toUi(today: LocalDate): List<RecentTransaction> =
        map { RecentTransaction(dayHeader(it.occurredAt.date, today), it.toItem(moneyFormatter)) }

    private companion object {
        /** A glance, not a history: the main screen stays short. */
        const val RECENT_COUNT = 4
    }
}
