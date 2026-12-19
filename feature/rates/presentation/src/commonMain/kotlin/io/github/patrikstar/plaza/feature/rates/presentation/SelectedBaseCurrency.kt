package io.github.patrikstar.plaza.feature.rates.presentation

import io.github.patrikstar.plaza.feature.rates.domain.RatesCurrencies
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The base currency shared by the rates screen and the picker sheet (one per app). In memory: it becomes a stored
 * preference in M2.
 */
internal class SelectedBaseCurrency {
    private val mutableBase = MutableStateFlow(RatesCurrencies.defaultBase)

    val base: StateFlow<Currency> = mutableBase.asStateFlow()

    fun select(currency: Currency) {
        mutableBase.value = currency
    }
}
