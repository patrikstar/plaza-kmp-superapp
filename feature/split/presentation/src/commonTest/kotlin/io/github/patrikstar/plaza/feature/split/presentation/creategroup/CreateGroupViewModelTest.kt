package io.github.patrikstar.plaza.feature.split.presentation.creategroup

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.settings.api.AppSettings
import io.github.patrikstar.plaza.feature.settings.api.AppSettingsSource
import io.github.patrikstar.plaza.feature.split.api.BankPayment
import io.github.patrikstar.plaza.feature.split.domain.NewGroup
import io.github.patrikstar.plaza.feature.split.presentation.NAME_MAX_LENGTH
import io.github.patrikstar.plaza.feature.split.presentation.NameError
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.presentation.testing.FakeGroupRepository
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow

@OptIn(ExperimentalCoroutinesApi::class)
class CreateGroupViewModelTest : MainDispatcherTest() {

    private val repository = FakeGroupRepository()
    private val navigator = Navigator(SplitRoute.Groups).apply { navigate(SplitRoute.CreateGroup()) }
    private val settingsSource = object : AppSettingsSource {
        override val settings = MutableStateFlow(AppSettings(defaultCurrency = Currency.UAH))
    }

    private fun createViewModel(route: SplitRoute.CreateGroup = SplitRoute.CreateGroup()) =
        CreateGroupViewModel(route, repository, settingsSource, navigator)

    @Test
    fun startsEmptyWithTheDefaultCurrencyAndNoErrors() {
        val state = createViewModel().state.value

        assertEquals(listOf("UAH", "EUR", "USD"), state.currencyCodes)
        assertEquals("UAH", state.selectedCurrencyCode)
        assertNull(state.nameError)
        assertFalse(state.canSave)
    }

    @Test
    fun defaultCurrencyComesFromSettings() {
        settingsSource.settings.value = AppSettings(defaultCurrency = Currency.USD)

        assertEquals("USD", createViewModel().state.value.selectedCurrencyCode)
    }

    @Test
    fun nameIsRequiredAndLimited() {
        val viewModel = createViewModel()

        viewModel.onIntent(CreateGroupIntent.NameChanged("  "))
        assertEquals(NameError.Required, viewModel.state.value.nameError)

        viewModel.onIntent(CreateGroupIntent.NameChanged("a".repeat(NAME_MAX_LENGTH + 1)))
        assertEquals(NameError.TooLong, viewModel.state.value.nameError)

        viewModel.onIntent(CreateGroupIntent.NameChanged("Hiking"))
        assertNull(viewModel.state.value.nameError)
        assertTrue(viewModel.state.value.canSave)
    }

    @Test
    fun membersAreAddedTrimmedAndDuplicatesRejected() {
        val viewModel = createViewModel()

        viewModel.onIntent(CreateGroupIntent.MemberAdded(" Olena "))
        viewModel.onIntent(CreateGroupIntent.MemberAdded("olena"))

        assertEquals(listOf("Olena"), viewModel.state.value.memberNames)
        assertEquals(NameError.Duplicate, viewModel.state.value.memberNameError)

        viewModel.onIntent(CreateGroupIntent.MemberAdded("Taras"))
        assertNull(viewModel.state.value.memberNameError)
        assertEquals(listOf("Olena", "Taras"), viewModel.state.value.memberNames)

        viewModel.onIntent(CreateGroupIntent.MemberRemoved(0))
        assertEquals(listOf("Taras"), viewModel.state.value.memberNames)
    }

    @Test
    fun blankMemberIsRejected() {
        val viewModel = createViewModel()

        viewModel.onIntent(CreateGroupIntent.MemberAdded("  "))

        assertEquals(NameError.Required, viewModel.state.value.memberNameError)
        assertTrue(viewModel.state.value.memberNames.isEmpty())
    }

    @Test
    fun unknownCurrencyIsIgnored() {
        val viewModel = createViewModel()

        viewModel.onIntent(CreateGroupIntent.CurrencySelected("XXX"))
        assertEquals("UAH", viewModel.state.value.selectedCurrencyCode)

        viewModel.onIntent(CreateGroupIntent.CurrencySelected("EUR"))
        assertEquals("EUR", viewModel.state.value.selectedCurrencyCode)
    }

    @Test
    fun saveCreatesGroupAndOpensItInsteadOfTheSheet() {
        val viewModel = createViewModel()
        viewModel.onIntent(CreateGroupIntent.NameChanged(" Hiking "))
        viewModel.onIntent(CreateGroupIntent.CurrencySelected("EUR"))
        viewModel.onIntent(CreateGroupIntent.MemberAdded("Olena"))

        viewModel.onIntent(CreateGroupIntent.SaveClicked)

        assertEquals(listOf(NewGroup("Hiking", Currency.EUR, listOf("Olena"))), repository.createdGroups)
        assertEquals(listOf(SplitRoute.Groups, SplitRoute.GroupDetails("new-1")), navigator.backStack.value)
    }

    @Test
    fun aGroupMadeForABankPaymentOpensItsExpense() {
        val payment = BankPayment("p1", "Corner Bistro", uah(320_00))
        val viewModel = createViewModel(SplitRoute.CreateGroup(payment))
        viewModel.onIntent(CreateGroupIntent.NameChanged("Hiking"))

        viewModel.onIntent(CreateGroupIntent.SaveClicked)

        assertEquals(listOf(SplitRoute.Groups, SplitRoute.AddExpense("new-1", payment)), navigator.backStack.value)
    }

    @Test
    fun saveWithoutNameShowsErrorAndCreatesNothing() {
        val viewModel = createViewModel()

        viewModel.onIntent(CreateGroupIntent.SaveClicked)

        assertEquals(NameError.Required, viewModel.state.value.nameError)
        assertTrue(repository.createdGroups.isEmpty())
        assertEquals(SplitRoute.CreateGroup(), navigator.current)
    }

    @Test
    fun failedSaveShowsErrorAndKeepsSheetOpen() {
        val viewModel = createViewModel()
        viewModel.onIntent(CreateGroupIntent.NameChanged("Hiking"))
        repository.writeError = AppError(CommonErrorCodes.UNKNOWN)

        viewModel.onIntent(CreateGroupIntent.SaveClicked)

        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)
        assertEquals(SplitRoute.CreateGroup(), navigator.current)
        assertTrue(viewModel.state.value.canSave)
    }

    @Test
    fun closeClosesSheet() {
        createViewModel().onIntent(CreateGroupIntent.CloseClicked)

        assertEquals(listOf(SplitRoute.Groups), navigator.backStack.value)
    }
}
