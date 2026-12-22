package io.github.patrikstar.plaza.feature.banking.presentation.overview

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.banking.domain.AccountRules
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankCard
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.OpenIdentityCheck
import io.github.patrikstar.plaza.feature.banking.presentation.shortIban
import io.github.patrikstar.plaza.feature.banking.presentation.toFace
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatus
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatusSource
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart

/** My cards and accounts (ADR-029); follows every change, a transfer or a frozen card shows at once. */
public class OverviewViewModel internal constructor(
    repository: BankingRepository,
    identity: IdentityStatusSource,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
    private val openIdentityCheck: OpenIdentityCheck,
) : MviViewModel<OverviewUiState, OverviewIntent, OverviewEffect>(OverviewUiState()) {

    init {
        // Accounts are here offline, too: they don't wait for the identity.
        val identityStatus = identity.status.onStart<IdentityStatus?> { emit(null) }
        combine(repository.observeAccounts(), repository.observeCards(), identityStatus, ::toState)
            .observeScreenContent(
                onBack = { navigator.back() },
                onValue = { state -> reduce { state } },
            )
    }

    override fun onIntent(intent: OverviewIntent) {
        when (intent) {
            is OverviewIntent.CardClicked -> if (currentState.cards.any { it.face.id == intent.cardId }) {
                navigator.navigate(BankingRoute.CardDetails(intent.cardId))
            }
            is OverviewIntent.AccountClicked -> if (currentState.accounts.any { it.id == intent.accountId }) {
                navigator.navigate(BankingRoute.AccountHistory(intent.accountId))
            }
            OverviewIntent.OpenAccountClicked -> if (currentState.canOpenAccount) {
                if (currentState.identity == IdentityStatus.Confirmed) {
                    navigator.navigate(BankingRoute.OpenAccount)
                } else {
                    openIdentityCheck.open()
                }
            }
            OverviewIntent.TransferClicked -> if (currentState.canTransfer) navigator.navigate(BankingRoute.Transfer())
            OverviewIntent.SendClicked -> navigator.navigate(BankingRoute.SendMoney())
            OverviewIntent.BackClicked -> navigator.back()
        }
    }

    private fun toState(
        accounts: List<BankAccount>,
        cards: List<BankCard>,
        identity: IdentityStatus?,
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
            canOpenAccount = AccountRules.currenciesLeft(accounts).isNotEmpty(),
            identity = identity,
        )
    }
}
