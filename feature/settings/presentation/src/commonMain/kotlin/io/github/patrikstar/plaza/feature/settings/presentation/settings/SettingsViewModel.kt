package io.github.patrikstar.plaza.feature.settings.presentation.settings

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.settings.api.AppSettings
import io.github.patrikstar.plaza.feature.settings.domain.SettingsRepository
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.AccountKind
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.CurrentAccount
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.OpenAppLock
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.OpenDeleteAccount
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.SignOut
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Theme, language and default currency (ADR-025), and sign-out. A choice is saved at once, without a Save button;
 * the screen shows what is stored, so it also follows a change made elsewhere.
 */
public class SettingsViewModel internal constructor(
    private val repository: SettingsRepository,
    account: CurrentAccount,
    private val signOut: SignOut,
    private val openDeleteAccount: OpenDeleteAccount,
    private val openAppLock: OpenAppLock,
    private val navigator: Navigator,
) : MviViewModel<SettingsUiState, SettingsIntent, SettingsEffect>(SettingsUiState()) {

    init {
        val content = combine(repository.settings, account.observe(), ::Pair)
        content.observeScreenContent(onBack = { navigator.back() }) { (settings, account) ->
            reduce {
                copy(
                    isLoading = false,
                    theme = settings.theme,
                    language = settings.language,
                    currencyCode = settings.defaultCurrency.code,
                    account = account,
                )
            }
        }
    }

    override fun onIntent(intent: SettingsIntent) {
        when (intent) {
            is SettingsIntent.ThemeSelected -> save { repository.setTheme(intent.theme) }
            is SettingsIntent.LanguageSelected -> save { repository.setLanguage(intent.language) }
            is SettingsIntent.CurrencySelected ->
                AppSettings.defaultCurrencyChoices.firstOrNull { it.code == intent.code }
                    ?.let { currency -> save { repository.setDefaultCurrency(currency) } }
            SettingsIntent.AppLockClicked -> openAppLock.open()
            SettingsIntent.SignOutClicked ->
                showDialog(SettingsDialog.ConfirmSignOut(isDemo = currentState.account == AccountKind.Demo))
            SettingsIntent.SignOutConfirmed -> {
                dismiss<SettingsDialog.ConfirmSignOut>()
                launchWithLoading { signOut.signOut() }
            }
            SettingsIntent.DeleteAccountClicked -> openDeleteAccount.open()
            SettingsIntent.BackClicked -> navigator.back()
        }
    }

    private fun save(write: suspend () -> Outcome<Unit>) {
        viewModelScope.launch { write().onError(::showError) }
    }
}
