package io.github.patrikstar.plaza.feature.settings.presentation.settings

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.settings.api.AppSettings
import io.github.patrikstar.plaza.feature.settings.domain.SettingsRepository
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.AppLockState
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.CurrentProfile
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.OpenAppLock
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.OpenPasswordChange
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Theme, language and default currency (ADR-025), and the way to the app lock and a new password. A choice is saved at once, without a Save
 * button; the screen shows what is stored, so it also follows a change made elsewhere.
 */
public class SettingsViewModel internal constructor(
    private val repository: SettingsRepository,
    account: CurrentProfile,
    appLock: AppLockState,
    private val openAppLock: OpenAppLock,
    private val openPasswordChange: OpenPasswordChange,
    private val navigator: Navigator,
) : MviViewModel<SettingsUiState, SettingsIntent, SettingsEffect>(SettingsUiState()) {

    init {
        val content = combine(repository.settings, account.observe(), appLock.observeIsOn(), ::Triple)
        // A tab: a failed load is shown inline (ADR-017 Amendment 2).
        content.observeScreenContent(onBack = null) { (settings, account, isAppLockOn) ->
            reduce {
                copy(
                    isLoading = false,
                    theme = settings.theme,
                    language = settings.language,
                    currencyCode = settings.defaultCurrency.code,
                    account = account,
                    isAppLockOn = isAppLockOn,
                )
            }
        }
    }

    override fun onIntent(intent: SettingsIntent) {
        when (intent) {
            is SettingsIntent.SettingClicked -> showDialog(SettingsDialog.Choice(intent.setting))
            is SettingsIntent.ThemeSelected -> save { repository.setTheme(intent.theme) }
            is SettingsIntent.LanguageSelected -> save { repository.setLanguage(intent.language) }
            is SettingsIntent.CurrencySelected ->
                AppSettings.defaultCurrencyChoices.firstOrNull { it.code == intent.code }
                    ?.let { currency -> save { repository.setDefaultCurrency(currency) } }
            SettingsIntent.AppLockClicked -> openAppLock.open()
            SettingsIntent.ChangePasswordClicked -> openPasswordChange.open()
            SettingsIntent.BackClicked -> navigator.back()
        }
    }

    private fun save(write: suspend () -> Outcome<Unit>) {
        dismiss<SettingsDialog.Choice>()
        viewModelScope.launch { write().onError(::showError) }
    }
}
