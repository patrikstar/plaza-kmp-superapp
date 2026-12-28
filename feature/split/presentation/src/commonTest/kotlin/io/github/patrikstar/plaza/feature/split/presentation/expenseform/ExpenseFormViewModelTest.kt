package io.github.patrikstar.plaza.feature.split.presentation.expenseform

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.ScreenDialogAction
import io.github.patrikstar.plaza.core.presentation.ScreenOverlays
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.rates.api.ExchangeRateSource
import io.github.patrikstar.plaza.feature.split.api.BankPayment
import io.github.patrikstar.plaza.feature.split.domain.Expense
import io.github.patrikstar.plaza.feature.split.domain.ExpenseDraft
import io.github.patrikstar.plaza.feature.split.domain.ExpenseId
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.Member
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.Split
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.presentation.testing.FakeGroupRepository
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseFormViewModelTest : MainDispatcherTest() {

    private val repository = FakeGroupRepository()
    private var rates = ExchangeRateSource { _, _ -> error("Same currency: no rate") }
    private val navigator = Navigator(SplitRoute.Groups).apply {
        navigate(SplitRoute.GroupDetails("lviv"))
        navigate(SplitRoute.AddExpense("lviv"))
    }

    private suspend fun loadedViewModel(groupId: String = "lviv"): ExpenseFormViewModel {
        repository.emitDetails(lviv())
        return ExpenseFormViewModel(SplitRoute.AddExpense(groupId), repository, rates, FakeMoneyFormatter, navigator)
    }

    private fun ExpenseFormViewModel.fill(title: String = "Taxi", amount: String = "300") {
        onIntent(ExpenseFormIntent.TitleChanged(title))
        onIntent(ExpenseFormIntent.AmountChanged(amount))
    }

    @Test
    fun isLoadingUntilGroupArrives() {
        val state = ExpenseFormViewModel(
            SplitRoute.AddExpense("lviv"),
            repository,
            rates,
            FakeMoneyFormatter,
            navigator,
        ).state.value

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

        val viewModel =
            ExpenseFormViewModel(SplitRoute.AddExpense("lviv"), repository, rates, FakeMoneyFormatter, navigator)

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
        val viewModel =
            ExpenseFormViewModel(SplitRoute.AddExpense("lviv"), repository, rates, FakeMoneyFormatter, navigator)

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
        val limit = ExpenseFormUiState.TITLE_MAX_LENGTH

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

        listOf("me", "andrii", "olena", "taras").forEach {
            viewModel.onIntent(ExpenseFormIntent.ParticipantToggled(it))
        }

        assertEquals(ParticipantsError.NoneSelected, viewModel.state.value.participantsError)
        assertFalse(viewModel.state.value.canSave)

        viewModel.onIntent(ExpenseFormIntent.ParticipantToggled("olena"))
        assertNull(viewModel.state.value.participantsError)
        assertTrue(viewModel.state.value.canSave)
    }

    @Test
    fun saveAddsExpenseAndClosesSheet() = runTest {
        val viewModel = loadedViewModel()
        viewModel.fill(title = "  Taxi ", amount = "1 234,5")
        viewModel.onIntent(ExpenseFormIntent.PayerSelected("olena"))
        viewModel.onIntent(ExpenseFormIntent.ParticipantToggled("taras"))

        viewModel.onIntent(ExpenseFormIntent.SaveClicked)

        assertEquals(
            listOf(
                GroupId("lviv") to ExpenseDraft(
                    title = "Taxi",
                    amount = Money(1_234_50, Currency.UAH),
                    paidBy = MemberId("olena"),
                    split = Split.Equal(listOf(MemberId("me"), MemberId("andrii"), MemberId("olena"))),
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

        viewModel.onIntent(ExpenseFormIntent.SaveClicked)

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

        viewModel.onIntent(ExpenseFormIntent.SaveClicked)

        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)
        assertEquals(SplitRoute.AddExpense("lviv"), navigator.current)
        assertTrue(viewModel.state.value.canSave)
    }

    @Test
    fun saveToDeletedGroupShowsNotFoundAndBackClosesSheet() = runTest {
        val viewModel = loadedViewModel()
        viewModel.fill()
        repository.addExpenseError = AppError(CommonErrorCodes.NOT_FOUND)

        viewModel.onIntent(ExpenseFormIntent.SaveClicked)

        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)
        viewModel.onDialogAction(ScreenDialog.NotFound, ScreenDialogAction.Back)
        assertEquals(listOf(SplitRoute.Groups, SplitRoute.GroupDetails("lviv")), navigator.backStack.value)
    }

    @Test
    fun saveWithoutConnectionShowsNoInternet() = runTest {
        val viewModel = loadedViewModel()
        viewModel.fill()
        repository.addExpenseError = AppError(ClientErrorCodes.NO_CONNECTION)

        viewModel.onIntent(ExpenseFormIntent.SaveClicked)

        assertEquals(ScreenDialog.NoInternet, viewModel.overlays.value.dialog)
        assertFalse(viewModel.overlays.value.isLoading)
    }

    @Test
    fun closeClickClosesSheetWithoutSaving() = runTest {
        val viewModel = loadedViewModel()
        viewModel.fill()

        viewModel.onIntent(ExpenseFormIntent.CloseClicked)

        assertEquals(listOf(SplitRoute.Groups, SplitRoute.GroupDetails("lviv")), navigator.backStack.value)
        assertTrue(repository.addedExpenses.isEmpty())
    }

    private val dinner = Expense(
        id = ExpenseId("e1"),
        title = "Dinner",
        amount = Money(1_234_50, Currency.UAH),
        paidBy = MemberId("olena"),
        split = Split.Equal(listOf(MemberId("olena"), MemberId("kyrylo"), MemberId("me"))),
    )

    private fun lvivWithDinner(): GroupDetails = lviv().copy(
        members = lviv().members + Member(MemberId("kyrylo"), "Kyrylo", isMe = false, isRemoved = true),
        expenses = listOf(dinner),
    )

    private suspend fun editingViewModel(expenseId: String = "e1"): ExpenseFormViewModel {
        val editRoute = SplitRoute.EditExpense("lviv", expenseId)
        navigator.back()
        navigator.navigate(editRoute)
        repository.emitDetails(lvivWithDinner())
        return ExpenseFormViewModel(editRoute, repository, rates, FakeMoneyFormatter, navigator)
    }

    @Test
    fun editStartsFromTheExpenseAndKeepsItsRemovedMember() = runTest {
        val state = editingViewModel().state.value

        assertTrue(state.isEditing)
        assertEquals("Dinner", state.title)
        assertEquals("1234.50", state.amount)
        assertEquals("olena", state.payerId)
        assertEquals(listOf("me", "andrii", "kyrylo", "olena", "taras"), state.members.map { it.id })
        assertEquals(listOf(true, false, true, true, false), state.members.map { it.isParticipant })
        assertTrue(state.canSave)
    }

    @Test
    fun addOffersOnlyMembersStillInTheGroup() = runTest {
        repository.emitDetails(lvivWithDinner())

        val state = ExpenseFormViewModel(
            SplitRoute.AddExpense("lviv"),
            repository,
            rates,
            FakeMoneyFormatter,
            navigator,
        ).state.value

        assertFalse(state.isEditing)
        assertTrue(state.members.none { it.id == "kyrylo" })
    }

    @Test
    fun saveUpdatesTheExpenseAndClosesSheet() = runTest {
        val viewModel = editingViewModel()
        viewModel.onIntent(ExpenseFormIntent.TitleChanged("Late dinner"))

        viewModel.onIntent(ExpenseFormIntent.SaveClicked)

        assertEquals(
            listOf(
                Triple(
                    GroupId("lviv"),
                    ExpenseId("e1"),
                    ExpenseDraft(
                        "Late dinner",
                        dinner.amount,
                        dinner.paidBy,
                        Split.Equal(listOf("me", "kyrylo", "olena").map(::MemberId)),
                    ),
                ),
            ),
            repository.updatedExpenses,
        )
        assertTrue(repository.addedExpenses.isEmpty())
        assertEquals(SplitRoute.GroupDetails("lviv"), navigator.current)
    }

    @Test
    fun deleteAsksFirstThenDeletesAndClosesSheet() = runTest {
        val viewModel = editingViewModel()

        viewModel.onIntent(ExpenseFormIntent.DeleteClicked)
        assertEquals(ExpenseFormDialog.ConfirmDelete, viewModel.overlays.value.dialog)
        assertTrue(repository.deletedExpenses.isEmpty())

        viewModel.onIntent(ExpenseFormIntent.DeleteConfirmed)
        assertEquals(listOf(GroupId("lviv") to ExpenseId("e1")), repository.deletedExpenses)
        assertEquals(SplitRoute.GroupDetails("lviv"), navigator.current)
        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
    }

    @Test
    fun failedDeleteShowsErrorAndKeepsSheetOpen() = runTest {
        val viewModel = editingViewModel()
        repository.writeError = AppError(CommonErrorCodes.UNKNOWN)

        viewModel.onIntent(ExpenseFormIntent.DeleteConfirmed)

        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)
        assertEquals(SplitRoute.EditExpense("lviv", "e1"), navigator.current)
    }

    @Test
    fun deleteIsNotOfferedWhenAdding() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onIntent(ExpenseFormIntent.DeleteClicked)

        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
    }

    @Test
    fun editingAnExpenseThatIsGoneShowsNotFound() = runTest {
        val viewModel = editingViewModel(expenseId = "gone")

        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)
        assertTrue(viewModel.state.value.isLoading)
    }

    @Test
    fun equalSplitShowsEachShareWithTheRemainderOnThePayer() = runTest {
        val viewModel = loadedViewModel()

        viewModel.fill(amount = "100")

        // 100,00 among 4: 25,00 each, no remainder; 1,01 among 4: 25 each and the remainder on whoever paid, me.
        assertEquals(List(4) { "UAH 2500" }, viewModel.state.value.members.map { it.share })
        viewModel.fill(amount = "1.01")
        assertEquals(listOf("UAH 26", "UAH 25", "UAH 25", "UAH 25"), viewModel.state.value.members.map { it.share })
    }

    @Test
    fun switchingToExactStartsFromAnEvenSplit() = runTest {
        val viewModel = loadedViewModel()
        viewModel.fill(amount = "100")
        viewModel.onIntent(ExpenseFormIntent.ParticipantToggled("taras"))

        viewModel.onIntent(ExpenseFormIntent.SplitModeSelected(SplitMode.Exact))

        val state = viewModel.state.value
        assertEquals(listOf("33.34", "33.33", "33.33", ""), state.members.map { it.value })
        assertNull(state.splitRemainder)
        assertTrue(state.canSave)
    }

    @Test
    fun exactAmountsMustAddUpToTheTotal() = runTest {
        val viewModel = loadedViewModel()
        viewModel.fill(amount = "100")
        viewModel.onIntent(ExpenseFormIntent.SplitModeSelected(SplitMode.Exact))

        viewModel.onIntent(ExpenseFormIntent.SplitValueChanged("me", "10"))
        assertEquals(SplitRemainder.Amount("UAH 1500", isOver = false), viewModel.state.value.splitRemainder)
        assertFalse(viewModel.state.value.canSave)

        viewModel.onIntent(ExpenseFormIntent.SplitValueChanged("me", "40"))
        assertEquals(SplitRemainder.Amount("UAH 1500", isOver = true), viewModel.state.value.splitRemainder)

        viewModel.onIntent(ExpenseFormIntent.SplitValueChanged("me", "25"))
        assertNull(viewModel.state.value.splitRemainder)
        assertTrue(viewModel.state.value.canSave)
    }

    @Test
    fun invalidSplitValueIsShownOnceEdited() = runTest {
        val viewModel = loadedViewModel()
        viewModel.fill(amount = "100")
        viewModel.onIntent(ExpenseFormIntent.SplitModeSelected(SplitMode.Shares))
        assertTrue(viewModel.state.value.members.all { it.valueError == null })

        viewModel.onIntent(ExpenseFormIntent.SplitValueChanged("olena", "0"))

        assertEquals(SplitValueError.OutOfRange, viewModel.state.value.members.single { it.id == "olena" }.valueError)
        assertFalse(viewModel.state.value.canSave)
    }

    @Test
    fun savesSharesWithTheirPreview() = runTest {
        val viewModel = loadedViewModel()
        viewModel.fill(amount = "100")
        viewModel.onIntent(ExpenseFormIntent.ParticipantToggled("andrii"))
        viewModel.onIntent(ExpenseFormIntent.ParticipantToggled("taras"))
        viewModel.onIntent(ExpenseFormIntent.SplitModeSelected(SplitMode.Shares))
        viewModel.onIntent(ExpenseFormIntent.SplitValueChanged("olena", "3"))

        assertEquals(listOf("UAH 2500", null, "UAH 7500", null), viewModel.state.value.members.map { it.share })
        viewModel.onIntent(ExpenseFormIntent.SaveClicked)

        val saved = repository.addedExpenses.single().second
        assertEquals(Split.Shares(mapOf(MemberId("me") to 1, MemberId("olena") to 3)), saved.split)
    }

    @Test
    fun percentagesMustAddUpTo100() = runTest {
        val viewModel = loadedViewModel()
        viewModel.fill(amount = "100")
        viewModel.onIntent(ExpenseFormIntent.SplitModeSelected(SplitMode.Percent))
        assertEquals(listOf("25", "25", "25", "25"), viewModel.state.value.members.map { it.value })

        viewModel.onIntent(ExpenseFormIntent.SplitValueChanged("me", "12,5"))
        assertEquals(SplitRemainder.Percent("12.5", isOver = false), viewModel.state.value.splitRemainder)

        viewModel.onIntent(ExpenseFormIntent.SplitValueChanged("andrii", "37.5"))
        assertNull(viewModel.state.value.splitRemainder)
        viewModel.onIntent(ExpenseFormIntent.SaveClicked)
        val saved = repository.addedExpenses.single().second.split
        assertEquals(
            Split.Percent(
                mapOf(
                    MemberId("me") to 12_50,
                    MemberId("andrii") to 37_50,
                    MemberId("olena") to 25_00,
                    MemberId("taras") to 25_00,
                ),
            ),
            saved,
        )
    }

    @Test
    fun joiningASharesSplitStartsWithOneShare() = runTest {
        val viewModel = loadedViewModel()
        viewModel.fill(amount = "100")
        viewModel.onIntent(ExpenseFormIntent.ParticipantToggled("taras"))
        viewModel.onIntent(ExpenseFormIntent.SplitModeSelected(SplitMode.Shares))

        viewModel.onIntent(ExpenseFormIntent.ParticipantToggled("taras"))

        assertEquals("1", viewModel.state.value.members.single { it.id == "taras" }.value)
    }

    @Test
    fun editingAnUnequalExpenseShowsItsSplit() = runTest {
        val editRoute = SplitRoute.EditExpense("lviv", "e9")
        navigator.back()
        navigator.navigate(editRoute)
        val rent = Expense(
            ExpenseId("e9"),
            "Rent",
            Money(100_00, Currency.UAH),
            MemberId("me"),
            Split.Exact(
                mapOf(
                    MemberId("me") to Money(70_00, Currency.UAH),
                    MemberId("olena") to Money(30_00, Currency.UAH),
                ),
            ),
        )
        repository.emitDetails(lviv().copy(expenses = listOf(rent)))

        val state = ExpenseFormViewModel(editRoute, repository, rates, FakeMoneyFormatter, navigator).state.value

        assertEquals(SplitMode.Exact, state.splitMode)
        assertEquals(listOf("70", "", "30", ""), state.members.map { it.value })
        assertEquals(listOf(true, false, true, false), state.members.map { it.isParticipant })
        assertTrue(state.canSave)
    }

    private suspend fun viewModelFor(payment: BankPayment): ExpenseFormViewModel {
        val route = SplitRoute.AddExpense("lviv", payment)
        navigator.back()
        navigator.navigate(route)
        repository.emitDetails(lviv())
        return ExpenseFormViewModel(route, repository, rates, FakeMoneyFormatter, navigator)
    }

    @Test
    fun aBankPaymentFillsTheFormInAndIsKeptWithTheExpense() = runTest {
        val viewModel = viewModelFor(BankPayment("p1", " Corner Bistro ", uah(320_50)))

        val state = viewModel.state.value
        assertEquals(listOf("Corner Bistro", "320.50", "me"), listOf(state.title, state.amount, state.payerId))
        assertEquals(BankPaymentUi("UAH 32050", PaymentConversion.NotNeeded), state.bankPayment)
        assertTrue(state.canSave)

        viewModel.onIntent(ExpenseFormIntent.SaveClicked)

        val draft = repository.addedExpenses.single().second
        assertEquals("p1" to uah(320_50), draft.bankPaymentId to draft.amount)
        assertEquals(SplitRoute.GroupDetails("lviv"), navigator.current)
    }

    @Test
    fun aPaymentInAnotherCurrencyIsConvertedAtTodaysRate() = runTest {
        rates = ExchangeRateSource { from, to -> Outcome.Success(ExchangeRate.parse(from, to, "50")) }

        val state = viewModelFor(BankPayment("p1", "Bistro", Money(6_10, Currency.EUR))).state.value

        assertEquals("305", state.amount)
        assertEquals(BankPaymentUi("EUR 610", PaymentConversion.TodaysRate), state.bankPayment)
    }

    @Test
    fun withoutARateTheAmountIsLeftToTheUser() = runTest {
        rates = ExchangeRateSource { _, _ -> Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION)) }

        val viewModel = viewModelFor(BankPayment("p1", "Bistro", Money(6_10, Currency.EUR)))

        assertEquals("", viewModel.state.value.amount)
        assertEquals(PaymentConversion.NoRate, viewModel.state.value.bankPayment?.conversion)
        assertFalse(viewModel.state.value.isLoading || viewModel.state.value.canSave)
        viewModel.onIntent(ExpenseFormIntent.AmountChanged("300"))
        assertTrue(viewModel.state.value.canSave)
    }

    @Test
    fun aLongNameOfAShopIsCutToTheLimit() = runTest {
        val state = viewModelFor(BankPayment("p1", "a".repeat(100), uah(1_00))).state.value

        assertEquals(state.titleMaxLength, state.title.length)
        assertTrue(state.canSave)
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
