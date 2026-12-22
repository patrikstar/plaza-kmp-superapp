package io.github.patrikstar.plaza.feature.settings.presentation.settings

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.settings.api.AppLanguage
import io.github.patrikstar.plaza.feature.settings.api.AppSettings
import io.github.patrikstar.plaza.feature.settings.api.ThemeMode

/** Each section lists its options in the order shown; the selected one is checked. */
public data class SettingsUiState(
    val isLoading: Boolean = true,
    val themes: List<ThemeMode> = ThemeMode.entries,
    val theme: ThemeMode = ThemeMode.System,
    val languages: List<AppLanguage> = AppLanguage.entries,
    val language: AppLanguage = AppLanguage.System,
    val currencyCodes: List<String> = AppSettings.defaultCurrencyChoices.map { it.code },
    val currencyCode: String = "",
)

public sealed interface SettingsIntent {
    public data class ThemeSelected(val theme: ThemeMode) : SettingsIntent

    public data class LanguageSelected(val language: AppLanguage) : SettingsIntent

    public data class CurrencySelected(val code: String) : SettingsIntent

    /** Asks first: opens [SettingsDialog.ConfirmSignOut]. */
    public data object SignOutClicked : SettingsIntent

    /** The confirm button of [SettingsDialog.ConfirmSignOut]; closes the dialog. */
    public data object SignOutConfirmed : SettingsIntent

    public data object DeleteAccountClicked : SettingsIntent

    public data object BackClicked : SettingsIntent
}

public sealed interface SettingsDialog : ScreenDialog.FeatureDialog {
    /** Signing out erases what the app keeps on the device (ADR-034). */
    public data object ConfirmSignOut : SettingsDialog
}

public sealed interface SettingsEffect
