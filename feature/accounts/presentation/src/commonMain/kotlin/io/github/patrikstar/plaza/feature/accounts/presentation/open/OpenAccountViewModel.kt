package io.github.patrikstar.plaza.feature.accounts.presentation.open

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountKind
import io.github.patrikstar.plaza.feature.accounts.api.AccountRules
import io.github.patrikstar.plaza.feature.accounts.domain.AccountsErrorCodes
import io.github.patrikstar.plaza.feature.accounts.domain.AccountsRepository
import io.github.patrikstar.plaza.feature.accounts.presentation.rateText
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import org.koin.core.annotation.InjectedParam

/**
 * The sheet that opens an account (ADR-018, ADR-036) or savings (ADR-055), by the [kind]. The account's id is made once per sheet, so a double tap or a
 * retry opens one account.
 */
public class OpenAccountViewModel internal constructor(
    @InjectedParam private val kind: AccountKind,
    private val repository: AccountsRepository,
    private val navigator: Navigator,
) : MviViewModel<OpenAccountUiState, OpenAccountIntent, OpenAccountEffect>(
    OpenAccountUiState(isSavings = kind == AccountKind.Savings),
) {
    private val id = AccountId(Uuid.random().toString())
    private var offers: List<Offer> = emptyList()
    private var isOpening = false
    private var isOpened = false

    init {
        val offers = when (kind) {
            AccountKind.Current -> repository.observeAccounts().map { accounts ->
                AccountRules.currenciesLeft(accounts).map { Offer(it.code, rate = null) }
            }
            AccountKind.Savings -> observeSavingsOffers()
        }
        offers.observeScreenContent(onBack = { navigator.back() }, onValue = ::show)
    }

    private fun observeSavingsOffers(): Flow<List<Offer>> = flow {
        // Asked once per sheet: without the rates there is nothing to offer.
        val rates = repository.savingsRates().getOrThrow()
        emitAll(
            combine(repository.observeAccounts(), repository.observeSavings()) { accounts, savings ->
                AccountRules.savingsCurrenciesLeft(accounts, savings).mapNotNull { currency ->
                    rates[currency]?.let { Offer(currency.code, rateText(it)) }
                }
            },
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
                reduce {
                    copy(
                        currencyCode = intent.currencyCode,
                        isCurrencyTaken = false,
                        rate = rateIn(intent.currencyCode),
                    )
                }
            }
            OpenAccountIntent.OpenClicked -> open()
            OpenAccountIntent.CloseClicked -> navigator.back()
        }
    }

    /** The account this sheet opens takes its currency, too: that is no reason to offer another one while it closes. */
    private fun show(offers: List<Offer>) {
        if (isOpening || isOpened) return
        this.offers = offers
        val left = offers.map { it.currencyCode }
        reduce {
            val selected = currencyCode.takeIf { it in left } ?: left.firstOrNull().orEmpty()
            copy(currencies = left, currencyCode = selected, rate = rateIn(selected))
        }
    }

    private fun rateIn(currencyCode: String): String? = offers.firstOrNull { it.currencyCode == currencyCode }?.rate

    private fun open() {
        val state = currentState
        val name = AccountRules.normalizeName(state.name)
        if (isOpening || isOpened || !state.canOpen || name == null) return
        val currency = AccountRules.CURRENCIES.first { it.code == state.currencyCode }
        isOpening = true
        launchWithLoading {
            try {
                openAccount(name, currency)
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

    private suspend fun openAccount(name: String, currency: Currency): Outcome<Unit> = when (kind) {
        AccountKind.Current -> repository.openAccount(id, name, currency)
        AccountKind.Savings -> repository.openSavings(id, name, currency)
    }

    /** A currency an account can be opened in; savings have a [rate]. */
    private class Offer(val currencyCode: String, val rate: String?)
}
