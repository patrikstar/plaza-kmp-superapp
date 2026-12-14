package io.github.patrikstar.plaza.feature.split.presentation.details

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.split.domain.Expense
import io.github.patrikstar.plaza.feature.split.domain.ExpenseId
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.Member
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.presentation.groups.BalanceUi
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.presentation.testing.FakeGroupRepository
import io.github.patrikstar.plaza.feature.split.presentation.testing.FakeMoneyFormatter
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
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class GroupDetailsViewModelTest {

    private val repository = FakeGroupRepository()
    private val navigator = Navigator(SplitRoute.Groups)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(groupId: String = "lviv") =
        GroupDetailsViewModel(groupId, repository, FakeMoneyFormatter, navigator)

    @Test
    fun isLoadingUntilRepositoryEmits() {
        val state = createViewModel().state.value

        assertTrue(state.isLoading)
        assertFalse(state.isNotFound)
        assertFalse(state.hasNoExpenses)
    }

    @Test
    fun mapsGroupToState() = runTest {
        val viewModel = createViewModel()

        repository.emitDetails(lviv())

        val state = viewModel.state.value
        assertFalse(state.isLoading)
        assertEquals("Weekend in Lviv", state.name)
        assertEquals(BalanceUi.YouAreOwed("+UAH 23000"), state.balance)
        assertEquals(
            listOf(
                ExpenseItem("e2", "Dinner", "UAH 268000", PayerUi.Member("Olena")),
                ExpenseItem("e1", "Hotel", "UAH 160000", PayerUi.You),
            ),
            state.expenses,
        )
    }

    @Test
    fun membersAreMeFirstThenByName() = runTest {
        val viewModel = createViewModel()

        repository.emitDetails(lviv())

        assertEquals(listOf("me", "andrii", "olena"), viewModel.state.value.members.map { it.id })
        assertEquals(listOf(true, false, false), viewModel.state.value.members.map { it.isMe })
    }

    @Test
    fun unknownGroupIsNotFound() = runTest {
        val viewModel = createViewModel(groupId = "missing")

        repository.emitDetails(lviv())

        val state = viewModel.state.value
        assertFalse(state.isLoading)
        assertTrue(state.isNotFound)
    }

    @Test
    fun groupWithoutExpensesHasNoExpensesState() = runTest {
        val viewModel = createViewModel()

        repository.emitDetails(lviv(expenses = emptyList()))

        assertTrue(viewModel.state.value.hasNoExpenses)
    }

    @Test
    fun groupDeletedWhileOpenBecomesNotFound() = runTest {
        val viewModel = createViewModel()
        repository.emitDetails(lviv())

        repository.emitDetails()

        assertTrue(viewModel.state.value.isNotFound)
    }

    @Test
    fun backClickPopsScreen() {
        navigator.navigate(SplitRoute.GroupDetails("lviv"))
        val viewModel = createViewModel()

        viewModel.onIntent(GroupDetailsIntent.BackClicked)

        assertEquals(listOf(SplitRoute.Groups), navigator.backStack.value)
    }

    @Test
    fun addExpenseClickOpensSheetForThisGroup() {
        navigator.navigate(SplitRoute.GroupDetails("lviv"))
        val viewModel = createViewModel()

        viewModel.onIntent(GroupDetailsIntent.AddExpenseClicked)

        assertEquals(
            listOf(SplitRoute.Groups, SplitRoute.GroupDetails("lviv"), SplitRoute.AddExpense("lviv")),
            navigator.backStack.value,
        )
    }

    private val everyone = listOf(MemberId("me"), MemberId("olena"), MemberId("andrii"))

    private fun lviv(
        expenses: List<Expense> = listOf(
            Expense(ExpenseId("e2"), "Dinner", Money(2_680_00, Currency.UAH), MemberId("olena"), everyone),
            Expense(ExpenseId("e1"), "Hotel", Money(1_600_00, Currency.UAH), MemberId("me"), everyone),
        ),
    ) = GroupDetails(
        group = Group(GroupId("lviv"), "Weekend in Lviv", Currency.UAH, Money(230_00, Currency.UAH), memberCount = 3),
        // Deliberately unsorted: the ViewModel orders them.
        members = listOf(
            Member(MemberId("olena"), "Olena", isMe = false),
            Member(MemberId("me"), "Dmytro", isMe = true),
            Member(MemberId("andrii"), "Andrii", isMe = false),
        ),
        expenses = expenses,
    )
}
