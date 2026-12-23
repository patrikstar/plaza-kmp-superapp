package io.github.patrikstar.plaza.feature.banking.presentation.issue

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.domain.CardId
import io.github.patrikstar.plaza.feature.banking.domain.CardNetwork
import io.github.patrikstar.plaza.feature.banking.domain.CardRules
import kotlin.uuid.Uuid

/**
 * The sheet that issues a card (ADR-018, ADR-041 Amendment 4). The card's id is made once per sheet, so a double tap or
 * a retry issues one card.
 */
public class IssueCardViewModel internal constructor(
    private val repository: BankingRepository,
    private val navigator: Navigator,
) : MviViewModel<IssueCardUiState, IssueCardIntent, IssueCardEffect>(IssueCardUiState()) {
    private val id = CardId(Uuid.random().toString())
    private var isIssuing = false
    private var isIssued = false

    init {
        repository.observeAccounts().observeScreenContent(
            onBack = { navigator.back() },
            onValue = ::showAccounts,
        )
    }

    override fun onIntent(intent: IssueCardIntent) {
        when (intent) {
            is IssueCardIntent.AccountSelected -> if (currentState.accounts.any { it.id == intent.accountId }) {
                reduce { copy(accountId = intent.accountId) }
            }
            is IssueCardIntent.NetworkSelected -> if (intent.networkKey in currentState.networks) {
                reduce { copy(networkKey = intent.networkKey) }
            }
            is IssueCardIntent.NameChanged -> reduce {
                copy(name = intent.name, isNameTooLong = CardRules.isNameTooLong(intent.name))
            }
            IssueCardIntent.IssueClicked -> issue()
            IssueCardIntent.CloseClicked -> navigator.back()
        }
    }

    private fun showAccounts(accounts: List<BankAccount>) {
        val shown = accounts.map { CardAccountUi(it.id.value, it.name, it.currency.code) }
        reduce {
            copy(
                accounts = shown,
                accountId = (shown.firstOrNull { it.id == accountId } ?: shown.firstOrNull())?.id,
            )
        }
    }

    private fun issue() {
        val state = currentState
        val accountId = state.accountId
        val network = CardNetwork.byKey(state.networkKey)
        if (isIssuing || isIssued || !state.canIssue || accountId == null || network == null) return
        isIssuing = true
        launchWithLoading {
            try {
                repository.issueCard(id, AccountId(accountId), network, CardRules.normalizeName(state.name))
                    .onSuccess {
                        isIssued = true
                        navigator.back()
                    }
                    .onError(::showError)
            } finally {
                isIssuing = false
            }
        }
    }
}
