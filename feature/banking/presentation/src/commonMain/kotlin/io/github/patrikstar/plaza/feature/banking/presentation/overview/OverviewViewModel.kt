package io.github.patrikstar.plaza.feature.banking.presentation.overview

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.banking.domain.AccountRules
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankCard
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.shortIban
import io.github.patrikstar.plaza.feature.banking.presentation.toFace
import kotlinx.coroutines.flow.combine

/** My cards and accounts (ADR-029); follows every change, a transfer or a frozen card shows at once. */
public class OverviewViewModel internal constructor(
    repository: BankingRepository,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<OverviewUiState, OverviewIntent, OverviewEffect>(OverviewUiState()) {

    init {
        combine(repository.observeAccounts(), repository.observeCards(), ::Pair)
            .observeScreenContent(
                onBack = { navigator.back() },
                onValue = { (accounts, cards) -> reduce { toState(accounts, cards) } },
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
                navigator.navigate(BankingRoute.OpenAccount)
            }
            OverviewIntent.TransferClicked -> if (currentState.canTransfer) navigator.navigate(BankingRoute.Transfer())
            OverviewIntent.SendClicked -> navigator.navigate(BankingRoute.SendMoney())
            OverviewIntent.BackClicked -> navigator.back()
        }
    }

    private fun toState(accounts: List<BankAccount>, cards: List<BankCard>): OverviewUiState {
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
            canOpenAccount = accounts.size < AccountRules.MAX_ACCOUNTS,
        )
    }
}
