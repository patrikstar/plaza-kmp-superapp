package io.github.patrikstar.plaza.feature.settings.api

import io.github.patrikstar.plaza.shared.kernel.Currency

/** The user's app-wide choices (ADR-025). The defaults are what a fresh install shows. */
public data class AppSettings(
    val theme: ThemeMode = ThemeMode.System,
    val language: AppLanguage = AppLanguage.System,
    /**
     * Preselected where the app asks for a currency: the Exchange rates base, a new Split group. That of the user's country
     * until they choose one (ADR-044).
     */
    val defaultCurrency: Currency = Currency.EUR,
) {
    public companion object {
        /** The currencies offered as default: those every mini-app supports. */
        public val defaultCurrencyChoices: List<Currency> = listOf(Currency.UAH, Currency.EUR, Currency.USD)
    }
}

public enum class ThemeMode { System, Light, Dark }

/** [tag] is a BCP 47 language tag; `null` follows the device. Each one needs its translations in every UI. */
public enum class AppLanguage(public val tag: String?) {
    System(null),
    English("en"),
    Ukrainian("uk"),
}
