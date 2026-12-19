package io.github.patrikstar.plaza.feature.settings.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.settings.api.AppLanguage
import io.github.patrikstar.plaza.feature.settings.api.AppSettingsSource
import io.github.patrikstar.plaza.feature.settings.api.ThemeMode
import io.github.patrikstar.plaza.shared.kernel.Currency

/** Settings stored on the device (ADR-025). A write fails only if the file can't be written. */
public interface SettingsRepository : AppSettingsSource {
    public suspend fun setTheme(theme: ThemeMode): Outcome<Unit>

    public suspend fun setLanguage(language: AppLanguage): Outcome<Unit>

    /** Must be one of `AppSettings.defaultCurrencyChoices`. */
    public suspend fun setDefaultCurrency(currency: Currency): Outcome<Unit>
}
