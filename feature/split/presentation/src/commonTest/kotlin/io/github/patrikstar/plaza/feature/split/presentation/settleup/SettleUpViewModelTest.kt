package io.github.patrikstar.plaza.feature.split.presentation.settleup

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.split.domain.Expense
import io.github.patrikstar.plaza.feature.split.domain.ExpenseId
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.Member
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.Split
import io.github.patrikstar.plaza.feature.split.presentation.details.PersonUi
import io.github.patrikstar.plaza.feature.split.presentation.navigation.PayThroughBanking
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitDebtPayment
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.presentation.testing.FakeGroupRepository
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class SettleUpViewModelTest {

    private val repository = FakeGroupRepository()
    private val annaPaysMe = SplitRoute.SettleUp("berlin", "anna", "me")
    private val navigator = Navigator(SplitRoute.Groups).apply {
        navigate(SplitRoute.GroupDetails("berlin"))
        navigate(annaPaysMe)
    }

    private val bankingPayments = mutableListOf<SplitDebtPayment>()
    private val payThroughBanking = PayThroughBanking { bankingPayments += it }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun loadedViewModel(route: SplitRoute.SettleUp = annaPaysMe): SettleUpViewModel {
        repository.emitDetails(berlin())
        return SettleUpViewModel(route, repository, payThroughBanking, navigator)
    }

    @Test
    fun isLoadingUntilGroupArrives() {
        val state = SettleUpViewModel(annaPaysMe, repository, payThroughBanking, navigator).state.value

        assertTrue(state.isLoading)
        assertFalse(state.canSave)
    }

    @Test
    fun prefillsTheAmountOfTheSuggestedTransfer() = runTest {
        val state = loadedViewModel().state.value

        assertEquals(PersonUi.Member("Anna"), state.from)
        assertEquals(PersonUi.You, state.to)
        assertEquals("30.50", state.amount)
        assertEquals("EUR", state.currencyCode)
        assertTrue(state.canSave)
    }

    @Test
    fun pairNotInThePlanStartsEmptyWithoutAnError() = runTest {
        val state = loadedViewModel(SplitRoute.SettleUp("berlin", "me", "anna")).state.value

        assertEquals("", state.amount)
        assertNull(state.amountError)
        assertFalse(state.canSave)
    }

    @Test
    fun saveRecordsTheEditedAmountAndClosesSheet() = runTest {
        val viewModel = loadedViewModel()
        viewModel.onIntent(SettleUpIntent.AmountChanged("10"))

        viewModel.onIntent(SettleUpIntent.SaveClicked)

        assertEquals(
            listOf(
                FakeGroupRepository.SettleUpCall(
                    GroupId("berlin"),
                    MemberId("anna"),
                    MemberId("me"),
                    Money(10_00, Currency.EUR),
                ),
            ),
            repository.settlements,
        )
        assertEquals(SplitRoute.GroupDetails("berlin"), navigator.current)
    }

    @Test
    fun invalidAmountShowsErrorAndRecordsNothing() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onIntent(SettleUpIntent.AmountChanged("0"))
        viewModel.onIntent(SettleUpIntent.SaveClicked)

        assertEquals(AmountInputError.NotPositive, viewModel.state.value.amountError)
        assertFalse(viewModel.state.value.canSave)
        assertTrue(repository.settlements.isEmpty())
    }

    @Test
    fun failedSaveShowsErrorAndStays() = runTest {
        val viewModel = loadedViewModel()
        repository.writeError = AppError(CommonErrorCodes.UNKNOWN)

        viewModel.onIntent(SettleUpIntent.SaveClicked)

        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)
        assertEquals(annaPaysMe, navigator.current)
        assertTrue(viewModel.state.value.canSave)
    }

    @Test
    fun saveToDeletedGroupShowsNotFound() = runTest {
        val viewModel = loadedViewModel()
        repository.writeError = AppError(CommonErrorCodes.NOT_FOUND)

        viewModel.onIntent(SettleUpIntent.SaveClicked)

        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)
    }

    @Test
    fun unknownMemberOrGroupShowsNotFound() = runTest {
        val ghost = loadedViewModel(SplitRoute.SettleUp("berlin", "ghost", "me"))
        val missingGroup = loadedViewModel(SplitRoute.SettleUp("missing", "anna", "me"))

        assertEquals(ScreenDialog.NotFound, ghost.overlays.value.dialog)
        assertEquals(ScreenDialog.NotFound, missingGroup.overlays.value.dialog)
    }

    @Test
    fun closeClickClosesSheet() = runTest {
        loadedViewModel().onIntent(SettleUpIntent.CloseClicked)

        assertEquals(SplitRoute.GroupDetails("berlin"), navigator.current)
    }

    @Test
    fun aDebtOfMineCanBePaidThroughBankingWithTheEditedAmount() = runTest {
        val viewModel = loadedViewModel(SplitRoute.SettleUp("berlin", "me", "anna"))
        viewModel.onIntent(SettleUpIntent.AmountChanged("12.40"))
        assertTrue(viewModel.state.value.canPayThroughBanking)

        viewModel.onIntent(SettleUpIntent.PayThroughBankingClicked)

        assertEquals(
            listOf(SplitDebtPayment("berlin", "KotlinConf", "me", "anna", "Anna", Money(12_40, Currency.EUR))),
            bankingPayments,
        )
        // Recorded only once the payment completes, by Banking.
        assertTrue(repository.settlements.isEmpty())
    }

    @Test
    fun someoneElsesDebtIsNotPaidFromMyBank() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onIntent(SettleUpIntent.PayThroughBankingClicked)

        assertFalse(viewModel.state.value.canPayThroughBanking)
        assertTrue(bankingPayments.isEmpty())
    }

    @Test
    fun anInvalidAmountIsNotPaidThroughBanking() = runTest {
        val viewModel = loadedViewModel(SplitRoute.SettleUp("berlin", "me", "anna"))
        viewModel.onIntent(SettleUpIntent.AmountChanged("0"))

        viewModel.onIntent(SettleUpIntent.PayThroughBankingClicked)

        assertFalse(viewModel.state.value.canPayThroughBanking)
        assertTrue(bankingPayments.isEmpty())
    }

    private fun berlin() = GroupDetails(
        group = Group(GroupId("berlin"), "KotlinConf", Currency.EUR, Money(30_50, Currency.EUR), memberCount = 2),
        members = listOf(
            Member(MemberId("me"), "Dmytro", isMe = true),
            Member(MemberId("anna"), "Anna", isMe = false),
        ),
        expenses = listOf(
            Expense(
                ExpenseId("e1"),
                "Dinner",
                Money(61_00, Currency.EUR),
                MemberId("me"),
                Split.Equal(listOf(MemberId("me"), MemberId("anna"))),
            ),
        ),
    )
}
