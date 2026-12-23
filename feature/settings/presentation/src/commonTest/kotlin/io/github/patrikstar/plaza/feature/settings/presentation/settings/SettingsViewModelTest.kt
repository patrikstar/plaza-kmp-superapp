package io.github.patrikstar.plaza.feature.settings.presentation.settings

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.settings.api.AppLanguage
import io.github.patrikstar.plaza.feature.settings.api.AppSettings
import io.github.patrikstar.plaza.feature.settings.api.ThemeMode
import io.github.patrikstar.plaza.feature.settings.domain.SettingsRepository
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.AccountKind
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.SettingsRoute
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest : MainDispatcherTest() {

    private data object Home : Route

    private val repository = FakeSettingsRepository()
    private val navigator = Navigator(Home).apply { navigate(SettingsRoute.Settings) }
    private var signOutCount = 0
    private var deleteAccountOpened = 0
    private var appLockOpened = 0

    private val account = MutableStateFlow(AccountKind.Own)

    private fun viewModel() =
        SettingsViewModel(
            repository,
            { account },
            { signOutCount++ },
            { deleteAccountOpened++ },
            { appLockOpened++ },
            navigator,
        )

    @Test
    fun showsStoredSettings() {
        repository.stored.value = AppSettings(ThemeMode.Dark, AppLanguage.Ukrainian, Currency.UAH)

        val state = viewModel().state.value

        assertFalse(state.isLoading)
        assertEquals(ThemeMode.Dark, state.theme)
        assertEquals(AppLanguage.Ukrainian, state.language)
        assertEquals("UAH", state.currencyCode)
        assertEquals(listOf("UAH", "EUR", "USD"), state.currencyCodes)
    }

    @Test
    fun followsWhoseAppItIs() {
        val viewModel = viewModel()
        assertEquals(AccountKind.Own, viewModel.state.value.account)

        account.value = AccountKind.None
        assertEquals(AccountKind.None, viewModel.state.value.account)
    }

    @Test
    fun theAppLockHasItsOwnScreen() {
        viewModel().onIntent(SettingsIntent.AppLockClicked)

        assertEquals(1, appLockOpened)
    }

    @Test
    fun leavingADemoIsAskedDifferently() {
        account.value = AccountKind.Demo
        val viewModel = viewModel()

        viewModel.onIntent(SettingsIntent.SignOutClicked)

        assertEquals(SettingsDialog.ConfirmSignOut(isDemo = true), viewModel.overlays.value.dialog)
    }

    @Test
    fun choicesAreSavedAndShown() {
        val viewModel = viewModel()

        viewModel.onIntent(SettingsIntent.ThemeSelected(ThemeMode.Light))
        viewModel.onIntent(SettingsIntent.LanguageSelected(AppLanguage.English))
        viewModel.onIntent(SettingsIntent.CurrencySelected("USD"))

        assertEquals(AppSettings(ThemeMode.Light, AppLanguage.English, Currency.USD), repository.stored.value)
        assertEquals(ThemeMode.Light, viewModel.state.value.theme)
        assertEquals("USD", viewModel.state.value.currencyCode)
    }

    @Test
    fun unknownCurrencyIsIgnored() {
        val viewModel = viewModel()

        viewModel.onIntent(SettingsIntent.CurrencySelected("GBP"))

        assertEquals(AppSettings(), repository.stored.value)
    }

    @Test
    fun failedWriteShowsError() {
        repository.failure = AppError(CommonErrorCodes.UNKNOWN)
        val viewModel = viewModel()

        viewModel.onIntent(SettingsIntent.ThemeSelected(ThemeMode.Dark))

        assertEquals(listOf<ScreenDialog>(ScreenDialog.GeneralError), viewModel.overlays.value.dialogs)
    }

    @Test
    fun signOutAsksFirst() {
        val viewModel = viewModel()

        viewModel.onIntent(SettingsIntent.SignOutClicked)
        assertEquals(SettingsDialog.ConfirmSignOut(isDemo = false), viewModel.overlays.value.dialog)
        assertEquals(0, signOutCount)

        viewModel.onIntent(SettingsIntent.SignOutConfirmed)
        assertEquals(null, viewModel.overlays.value.dialog)
        assertEquals(1, signOutCount)
    }

    @Test
    fun deleteAccountOpensItsScreen() {
        viewModel().onIntent(SettingsIntent.DeleteAccountClicked)

        assertEquals(1, deleteAccountOpened)
    }

    @Test
    fun backLeavesSettings() {
        viewModel().onIntent(SettingsIntent.BackClicked)

        assertEquals(listOf<Route>(Home), navigator.backStack.value)
    }

    private class FakeSettingsRepository : SettingsRepository {
        val stored = MutableStateFlow(AppSettings())
        var failure: AppError? = null

        override val settings = stored

        override suspend fun setTheme(theme: ThemeMode) = write { copy(theme = theme) }

        override suspend fun setLanguage(language: AppLanguage) = write { copy(language = language) }

        override suspend fun setDefaultCurrency(currency: Currency) = write { copy(defaultCurrency = currency) }

        private fun write(change: AppSettings.() -> AppSettings): Outcome<Unit> {
            failure?.let { return Outcome.Failure(it) }
            stored.update(change)
            return Outcome.Success(Unit)
        }
    }
}
