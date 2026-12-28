package io.github.patrikstar.plaza.feature.settings.presentation.settings

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.settings.api.AppLanguage
import io.github.patrikstar.plaza.feature.settings.api.AppSettings
import io.github.patrikstar.plaza.feature.settings.api.ThemeMode
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.ProfileKind

/** What is set now, and what each setting can be, in the order shown. */
public data class SettingsUiState(
    val isLoading: Boolean = true,
    val themes: List<ThemeMode> = ThemeMode.entries,
    val theme: ThemeMode = ThemeMode.System,
    val languages: List<AppLanguage> = AppLanguage.entries,
    val language: AppLanguage = AppLanguage.System,
    val currencyCodes: List<String> = AppSettings.defaultCurrencyChoices.map { it.code },
    val currencyCode: String = "",
    /** `null` until it is known. */
    val account: ProfileKind? = null,
    val isAppLockOn: Boolean = false,
) {
    /** Signed in, Settings is a tab (ADR-045); from the intro it is a screen to come back from. */
    val canGoBack: Boolean get() = account == ProfileKind.None

    val canLockApp: Boolean get() = account == ProfileKind.Own

    /** A demo has no password. */
    val canChangePassword: Boolean get() = account == ProfileKind.Own
}

/** The settings chosen from a list. */
public enum class AppSetting { Theme, Language, DefaultCurrency }

public sealed interface SettingsIntent {
    /** Opens [SettingsDialog.Choice]. */
    public data class SettingClicked(val setting: AppSetting) : SettingsIntent

    /** This and the next two close [SettingsDialog.Choice]. */
    public data class ThemeSelected(val theme: ThemeMode) : SettingsIntent

    public data class LanguageSelected(val language: AppLanguage) : SettingsIntent

    public data class CurrencySelected(val code: String) : SettingsIntent

    public data object AppLockClicked : SettingsIntent

    public data object ChangePasswordClicked : SettingsIntent

    public data object BackClicked : SettingsIntent
}

public sealed interface SettingsDialog : ScreenDialog.FeatureDialog {
    public data class Choice(val setting: AppSetting) : SettingsDialog
}

public sealed interface SettingsEffect
