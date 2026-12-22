package io.github.patrikstar.plaza.feature.banking.presentation.open

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.AccountRules
import io.github.patrikstar.plaza.feature.banking.domain.BankingErrorCodes
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import kotlin.uuid.Uuid

/**
 * The sheet that opens an account (ADR-018, ADR-036). The account's id is made once per sheet, so a double tap or a
 * retry opens one account.
 */
public class OpenAccountViewModel internal constructor(
    private val repository: BankingRepository,
    private val navigator: Navigator,
) : MviViewModel<OpenAccountUiState, OpenAccountIntent, OpenAccountEffect>(
    OpenAccountUiState(
        currencies = AccountRules.CURRENCIES.map { it.code },
        currencyCode = AccountRules.CURRENCIES.first().code,
    ),
) {
    private val id = AccountId(Uuid.random().toString())
    private var isOpening = false
    private var isOpened = false

    override fun onIntent(intent: OpenAccountIntent) {
        when (intent) {
            is OpenAccountIntent.NameChanged -> reduce {
                copy(
                    name = intent.name,
                    isNameTooLong = intent.name.trim().length > AccountRules.MAX_NAME_LENGTH,
                    canOpen = AccountRules.normalizeName(intent.name) != null && !isLimitReached,
                )
            }
            is OpenAccountIntent.CurrencySelected -> if (intent.currencyCode in currentState.currencies) {
                reduce { copy(currencyCode = intent.currencyCode) }
            }
            OpenAccountIntent.OpenClicked -> open()
            OpenAccountIntent.CloseClicked -> navigator.back()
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
                        if (error.code == BankingErrorCodes.TOO_MANY_ACCOUNTS) {
                            reduce { copy(isLimitReached = true, canOpen = false) }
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
