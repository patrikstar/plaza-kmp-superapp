package io.github.patrikstar.plaza.feature.rates.presentation

import io.github.patrikstar.plaza.feature.rates.domain.RatesCurrencies
import io.github.patrikstar.plaza.feature.settings.api.AppSettingsSource
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * The base currency shared by the rates screen and the picker sheet (one per app): the one picked in the sheet,
 * until then the default currency from Settings (ADR-025). The pick lasts until the app is closed.
 */
internal class SelectedBaseCurrency(settingsSource: AppSettingsSource) {
    private val picked = MutableStateFlow<Currency?>(null)

    val base: Flow<Currency> = combine(picked, settingsSource.settings) { picked, settings ->
        picked ?: RatesCurrencies.byCode(settings.defaultCurrency.code) ?: RatesCurrencies.defaultBase
    }.distinctUntilChanged()

    fun select(currency: Currency) {
        picked.value = currency
    }
}
