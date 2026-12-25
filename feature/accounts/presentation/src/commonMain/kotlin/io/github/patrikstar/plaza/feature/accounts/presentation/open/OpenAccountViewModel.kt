package io.github.patrikstar.plaza.feature.accounts.presentation.open

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountRules
import io.github.patrikstar.plaza.feature.accounts.domain.AccountsErrorCodes
import io.github.patrikstar.plaza.feature.accounts.domain.AccountsRepository
import kotlin.uuid.Uuid

/**
 * The sheet that opens an account (ADR-018, ADR-036). The account's id is made once per sheet, so a double tap or a
 * retry opens one account.
 */
public class OpenAccountViewModel internal constructor(
    private val repository: AccountsRepository,
    private val navigator: Navigator,
) : MviViewModel<OpenAccountUiState, OpenAccountIntent, OpenAccountEffect>(OpenAccountUiState()) {
    private val id = AccountId(Uuid.random().toString())
    private var isOpening = false
    private var isOpened = false

    init {
        repository.observeAccounts().observeScreenContent(
            onBack = { navigator.back() },
            onValue = { accounts -> showCurrencies(AccountRules.currenciesLeft(accounts).map { it.code }) },
        )
    }

    override fun onIntent(intent: OpenAccountIntent) {
        when (intent) {
            is OpenAccountIntent.NameChanged -> reduce {
                copy(
                    name = intent.name,
                    isNameTooLong = intent.name.trim().length > AccountRules.MAX_NAME_LENGTH,
                )
            }
            is OpenAccountIntent.CurrencySelected -> if (intent.currencyCode in currentState.currencies) {
                reduce { copy(currencyCode = intent.currencyCode, isCurrencyTaken = false) }
            }
            OpenAccountIntent.OpenClicked -> open()
            OpenAccountIntent.CloseClicked -> navigator.back()
        }
    }

    /** The account this sheet opens takes its currency, too: that is no reason to offer another one while it closes. */
    private fun showCurrencies(left: List<String>) {
        if (isOpening || isOpened) return
        reduce {
            copy(currencies = left, currencyCode = currencyCode.takeIf { it in left } ?: left.firstOrNull().orEmpty())
        }
    }

    private fun open() {
        val state = currentState
        val name = AccountRules.normalizeName(state.name)
        if (isOpening || isOpened || !state.canOpen || name == null) return
        val currency = AccountRules.CURRENCIES.first { it.code == state.currencyCode }
        isOpening = true
        launchWithLoading {
            try {
                repository.openAccount(id, name, currency)
                    .onSuccess {
                        isOpened = true
                        navigator.back()
                    }
                    .onError { error ->
                        if (error.code == AccountsErrorCodes.CURRENCY_TAKEN) {
                            reduce { copy(isCurrencyTaken = true) }
                        } else {
                            showError(error)
                        }
                    }
            } finally {
                isOpening = false
            }
        }
    }
}
