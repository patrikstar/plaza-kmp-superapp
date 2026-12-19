package io.github.patrikstar.plaza.feature.rates.presentation.rates

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.rates.domain.ExchangeRatesRepository
import io.github.patrikstar.plaza.feature.rates.domain.RatesSnapshot
import io.github.patrikstar.plaza.feature.rates.presentation.SelectedBaseCurrency
import io.github.patrikstar.plaza.feature.rates.presentation.navigation.RatesRoute
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

/**
 * Rates from the selected base currency, and the typed amount converted into each (ADR-023). Loads again when the
 * base changes; pull to refresh skips the cache.
 */
@OptIn(ExperimentalCoroutinesApi::class)
public class RatesViewModel internal constructor(
    private val repository: ExchangeRatesRepository,
    private val selectedBase: SelectedBaseCurrency,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<RatesUiState, RatesIntent, RatesEffect>(RatesUiState()) {

    private var snapshot: RatesSnapshot? = null

    init {
        selectedBase.base
            .flatMapLatest { base ->
                flow { emit(repository.rates(base).getOrThrow()) }
                    .onStart { reduce { copy(isLoading = true, baseCode = base.code, rows = emptyList()) } }
            }
            .observeScreenContent(onBack = { navigator.back() }, onValue = ::show)
    }

    override fun onIntent(intent: RatesIntent) {
        when (intent) {
            is RatesIntent.AmountChanged -> {
                reduce { copy(amountInput = intent.text) }
                snapshot?.let(::show)
            }
            RatesIntent.BaseClicked -> navigator.navigate(RatesRoute.PickBase)
            RatesIntent.RefreshPulled -> refresh()
            RatesIntent.BackClicked -> navigator.back()
        }
    }

    private fun refresh() {
        val base = snapshot?.base ?: return
        if (currentState.isRefreshing) return
        viewModelScope.launch {
            reduce { copy(isRefreshing = true) }
            // A failure here means there was nothing cached either (the repository serves stale rates otherwise).
            repository.rates(base, forceRefresh = true)
                .onSuccess(::show)
                .onError(::showError)
            reduce { copy(isRefreshing = false) }
        }
    }

    private fun show(rates: RatesSnapshot) {
        snapshot = rates
        val parsed = AmountParser.parse(currentState.amountInput, rates.base)
        val amount = (parsed as? AmountParseResult.Valid)?.money
        reduce {
            copy(
                isLoading = false,
                baseCode = rates.base.code,
                // An empty field isn't a mistake here: the rows just show the rates.
                amountError = (parsed as? AmountParseResult.Invalid)?.error?.takeIf { it != AmountInputError.Required },
                rows = rates.rates.map { rate -> rate.toRow(amount) },
                isStale = rates.isStale,
            )
        }
    }

    private fun ExchangeRate.toRow(amount: Money?): RateRow = RateRow(
        code = to.code,
        rate = toPlainString(),
        converted = amount?.let { convertOrNull(it) }?.let(moneyFormatter::formatAbsolute),
    )

    /** An amount near `Long.MAX_VALUE` minor units can overflow; that row shows no result instead of crashing. */
    private fun ExchangeRate.convertOrNull(amount: Money): Money? = try {
        convert(amount)
    } catch (overflow: ArithmeticException) {
        null
    }
}
