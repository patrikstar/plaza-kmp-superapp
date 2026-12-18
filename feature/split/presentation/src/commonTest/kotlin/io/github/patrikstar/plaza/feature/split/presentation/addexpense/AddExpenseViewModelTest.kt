package io.github.patrikstar.plaza.feature.split.presentation.addexpense

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.ScreenDialogAction
import io.github.patrikstar.plaza.core.presentation.ScreenOverlays
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.Member
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.NewExpense
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.presentation.testing.FakeGroupRepository
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AddExpenseViewModelTest {

    private val repository = FakeGroupRepository()
    private val navigator = Navigator(SplitRoute.Groups).apply {
        navigate(SplitRoute.GroupDetails("lviv"))
        navigate(SplitRoute.AddExpense("lviv"))
    }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun loadedViewModel(groupId: String = "lviv"): AddExpenseViewModel {
        repository.emitDetails(lviv())
        return AddExpenseViewModel(groupId, repository, navigator)
    }

    private fun AddExpenseViewModel.fill(title: String = "Taxi", amount: String = "300") {
        onIntent(AddExpenseIntent.TitleChanged(title))
        onIntent(AddExpenseIntent.AmountChanged(amount))
    }

    @Test
    fun isLoadingUntilGroupArrives() {
        val state = AddExpenseViewModel("lviv", repository, navigator).state.value

        assertTrue(state.isLoading)
        assertFalse(state.canSave)
    }

    @Test
    fun defaultsToMeAsPayerAndEveryoneAsParticipant() = runTest {
        val state = loadedViewModel().state.value

        assertFalse(state.isLoading)
        assertEquals("UAH", state.currencyCode)
        assertEquals("me", state.payerId)
        assertEquals(listOf("me", "andrii", "olena", "taras"), state.members.map { it.id })
        assertTrue(state.members.all { it.isParticipant })
    }

    @Test
    fun unknownGroupShowsNotFoundAndBackClosesSheet() = runTest {
        val viewModel = loadedViewModel(groupId = "missing")

        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)
        assertTrue(viewModel.state.value.isLoading)
        assertFalse(viewModel.state.value.canSave)

        viewModel.onDialogAction(ScreenDialog.NotFound, ScreenDialogAction.Back)
        assertEquals(listOf(SplitRoute.Groups, SplitRoute.GroupDetails("lviv")), navigator.backStack.value)
    }

    @Test
    fun failedLoadShowsBlockingDialogAndKeepsFormDisabled() = runTest {
        repository.observeDetailsError = IllegalStateException("boom")

        val viewModel = AddExpenseViewModel("lviv", repository, navigator)

        val expected = ScreenDialog.LoadFailed(CommonErrorCodes.UNKNOWN, canGoBack = true)
        assertEquals(expected, viewModel.overlays.value.dialog)
        assertTrue(viewModel.state.value.isLoading)
        assertFalse(viewModel.state.value.canSave)
        assertEquals(SplitRoute.AddExpense("lviv"), navigator.current)
    }

    @Test
    fun retryAfterFailedLoadLoadsTheForm() = runTest {
        repository.observeDetailsError = IllegalStateException("boom")
        repository.emitDetails(lviv())
        val viewModel = AddExpenseViewModel("lviv", repository, navigator)

        repository.observeDetailsError = null
        viewModel.onDialogAction(viewModel.overlays.value.dialog!!, ScreenDialogAction.Retry)

        assertFalse(viewModel.state.value.isLoading)
        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
    }

    @Test
    fun formIsASnapshotOfTheGroup() = runTest {
        val viewModel = loadedViewModel()

        val renamed = lviv().members.map { if (it.id == MemberId("olena")) it.copy(name = "Olha") else it }
        repository.emitDetails(lviv().copy(members = renamed))

        assertEquals("Olena", viewModel.state.value.members.single { it.id == "olena" }.name)
    }

    @Test
    fun emptyFormCannotBeSavedButShowsNoErrors() = runTest {
        val state = loadedViewModel().state.value

        assertFalse(state.canSave)
        assertNull(state.titleError)
        assertNull(state.amountError)
        assertNull(state.participantsError)
    }

    @Test
    fun validFormCanBeSaved() = runTest {
        val viewModel = loadedViewModel()

        viewModel.fill()

        assertTrue(viewModel.state.value.canSave)
    }

    @Test
    fun touchedFieldsShowErrors() = runTest {
        val viewModel = loadedViewModel()

        viewModel.fill(title = "   ", amount = "abc")

        assertEquals(TitleError.Required, viewModel.state.value.titleError)
        assertEquals(AmountInputError.InvalidFormat, viewModel.state.value.amountError)
        assertFalse(viewModel.state.value.canSave)
    }

    @Test
    fun titleLongerThanLimitIsRejectedAfterTrimming() = runTest {
        val viewModel = loadedViewModel()
        val limit = AddExpenseUiState.TITLE_MAX_LENGTH

        viewModel.fill(title = "  " + "a".repeat(limit) + "  ")
        assertNull(viewModel.state.value.titleError)

        viewModel.fill(title = "a".repeat(limit + 1))
        assertEquals(TitleError.TooLong, viewModel.state.value.titleError)
    }

    @Test
    fun zeroAmountIsRejected() = runTest {
        val viewModel = loadedViewModel()

        viewModel.fill(amount = "0,00")

        assertEquals(AmountInputError.NotPositive, viewModel.state.value.amountError)
        assertFalse(viewModel.state.value.canSave)
    }

    @Test
    fun deselectingEveryoneShowsParticipantsError() = runTest {
        val viewModel = loadedViewModel()
        viewModel.fill()

        listOf("me", "andrii", "olena", "taras").forEach { viewModel.onIntent(AddExpenseIntent.ParticipantToggled(it)) }

        assertEquals(ParticipantsError.NoneSelected, viewModel.state.value.participantsError)
        assertFalse(viewModel.state.value.canSave)

        viewModel.onIntent(AddExpenseIntent.ParticipantToggled("olena"))
        assertNull(viewModel.state.value.participantsError)
        assertTrue(viewModel.state.value.canSave)
    }

    @Test
    fun saveAddsExpenseAndClosesSheet() = runTest {
        val viewModel = loadedViewModel()
        viewModel.fill(title = "  Taxi ", amount = "1 234,5")
        viewModel.onIntent(AddExpenseIntent.PayerSelected("olena"))
        viewModel.onIntent(AddExpenseIntent.ParticipantToggled("taras"))

        viewModel.onIntent(AddExpenseIntent.SaveClicked)

        assertEquals(
            listOf(
                GroupId("lviv") to NewExpense(
                    title = "Taxi",
                    amount = Money(1_234_50, Currency.UAH),
                    paidBy = MemberId("olena"),
                    participants = listOf(MemberId("me"), MemberId("andrii"), MemberId("olena")),
                ),
            ),
            repository.addedExpenses,
        )
        assertEquals(listOf(SplitRoute.Groups, SplitRoute.GroupDetails("lviv")), navigator.backStack.value)
        assertFalse(viewModel.overlays.value.isLoading)
    }

    @Test
    fun invalidSaveShowsAllErrorsAndSavesNothing() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onIntent(AddExpenseIntent.SaveClicked)

        assertEquals(TitleError.Required, viewModel.state.value.titleError)
        assertEquals(AmountInputError.Required, viewModel.state.value.amountError)
        assertTrue(repository.addedExpenses.isEmpty())
        assertEquals(SplitRoute.AddExpense("lviv"), navigator.current)
    }

    @Test
    fun failedSaveShowsErrorAndKeepsSheetOpen() = runTest {
        val viewModel = loadedViewModel()
        viewModel.fill()
        repository.addExpenseError = AppError(CommonErrorCodes.UNKNOWN)

        viewModel.onIntent(AddExpenseIntent.SaveClicked)

        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)
        assertEquals(SplitRoute.AddExpense("lviv"), navigator.current)
        assertTrue(viewModel.state.value.canSave)
    }

    @Test
    fun saveToDeletedGroupShowsNotFoundAndBackClosesSheet() = runTest {
        val viewModel = loadedViewModel()
        viewModel.fill()
        repository.addExpenseError = AppError(CommonErrorCodes.NOT_FOUND)

        viewModel.onIntent(AddExpenseIntent.SaveClicked)

        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)
        viewModel.onDialogAction(ScreenDialog.NotFound, ScreenDialogAction.Back)
        assertEquals(listOf(SplitRoute.Groups, SplitRoute.GroupDetails("lviv")), navigator.backStack.value)
    }

    @Test
    fun saveWithoutConnectionShowsNoInternet() = runTest {
        val viewModel = loadedViewModel()
        viewModel.fill()
        repository.addExpenseError = AppError(ClientErrorCodes.NO_CONNECTION)

        viewModel.onIntent(AddExpenseIntent.SaveClicked)

        assertEquals(ScreenDialog.NoInternet, viewModel.overlays.value.dialog)
        assertFalse(viewModel.overlays.value.isLoading)
    }

    @Test
    fun closeClickClosesSheetWithoutSaving() = runTest {
        val viewModel = loadedViewModel()
        viewModel.fill()

        viewModel.onIntent(AddExpenseIntent.CloseClicked)

        assertEquals(listOf(SplitRoute.Groups, SplitRoute.GroupDetails("lviv")), navigator.backStack.value)
        assertTrue(repository.addedExpenses.isEmpty())
    }

    private fun lviv() = GroupDetails(
        group = Group(GroupId("lviv"), "Weekend in Lviv", Currency.UAH, Money(230_00, Currency.UAH), memberCount = 4),
        // Deliberately unsorted: the ViewModel orders them (me first, then by name).
        members = listOf(
            Member(MemberId("olena"), "Olena", isMe = false),
            Member(MemberId("taras"), "Taras", isMe = false),
            Member(MemberId("me"), "Dmytro", isMe = true),
            Member(MemberId("andrii"), "Andrii", isMe = false),
        ),
        expenses = emptyList(),
    )
}
