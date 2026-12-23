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
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart

/**
 * The app's main screen (ADR-041): my cards and accounts (ADR-029), and the way to every mini-app. Follows every change, a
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
        val recent = repository.observeRecentTransactions(RECENT_COUNT).onStart { emit(emptyList()) }
        combine(repository.observeAccounts(), repository.observeCards(), identityStatus, recent, ::toState)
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
            is OverviewIntent.CardClicked -> if (currentState.cards.any { it.face.id == intent.cardId }) {
                navigator.navigate(BankingRoute.CardDetails(intent.cardId))
            }
            is OverviewIntent.AccountClicked -> if (currentState.accounts.any { it.id == intent.accountId }) {
                navigator.navigate(BankingRoute.AccountHistory(intent.accountId))
            }
            is OverviewIntent.RecentClicked -> openRecent(intent.transactionId)
            OverviewIntent.OpenAccountClicked -> if (currentState.canOpenAccount) {
                if (currentState.identity == IdentityStatus.Confirmed) {
                    navigator.navigate(BankingRoute.OpenAccount)
                } else {
                    openIdentityCheck.open()
                }
            }
            OverviewIntent.TransferClicked -> if (currentState.canTransfer) navigator.navigate(BankingRoute.Transfer())
            OverviewIntent.SendClicked -> navigator.navigate(BankingRoute.SendMoney())
            is OverviewIntent.MiniAppClicked -> miniAppsById[intent.id]?.let { navigator.navigate(it.entryRoute) }
            OverviewIntent.SettingsClicked -> openSettings.open()
        }
    }

    private fun openRecent(transactionId: String) {
        val recent = currentState.recent.firstOrNull { it.transaction.id == transactionId } ?: return
        val paymentId = recent.transaction.paymentId
        navigator.navigate(
            if (paymentId !=
                null
            ) {
                BankingRoute.PaymentDetails(paymentId)
            } else {
                BankingRoute.AccountHistory(recent.accountId)
            },
        )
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
        recent: List<BankTransaction>,
    ): OverviewUiState {
        val byId = accounts.associateBy { it.id }
        return OverviewUiState(
            isLoading = false,
            cards = cards.mapNotNull { card ->
                val account = byId[card.accountId] ?: return@mapNotNull null
                OverviewCard(card.toFace(), account.name, moneyFormatter.formatAbsolute(account.balance))
            },
            accounts = accounts.map { account ->
                AccountRow(
                    id = account.id.value,
                    name = account.name,
                    iban = shortIban(account.iban),
                    balance = moneyFormatter.formatAbsolute(account.balance),
                    currencyCode = account.currency.code,
                    cardCount = cards.count { it.accountId == account.id },
                )
            },
            recent = recent.map {
                RecentTransaction(it.accountId.value, dayHeader(it.occurredAt.date, today()), it.toItem(moneyFormatter))
            },
            canOpenAccount = AccountRules.currenciesLeft(accounts).isNotEmpty(),
            identity = identity,
        )
    }

    private companion object {
        /** A glance, not a history: the main screen stays short. */
        const val RECENT_COUNT = 3
    }
}
