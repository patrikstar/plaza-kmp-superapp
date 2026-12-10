package io.github.patrikstar.plaza.feature.split.presentation.groups

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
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
class GroupsViewModelTest {

    private val repository = FakeGroupRepository()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel() = GroupsViewModel(repository, FakeMoneyFormatter)

    @Test
    fun isLoadingUntilRepositoryEmits() {
        val viewModel = createViewModel()

        assertTrue(viewModel.state.value.isLoading)
        assertFalse(viewModel.state.value.isEmpty)
    }

    @Test
    fun mapsBalancesToUiCases() = runTest {
        val viewModel = createViewModel()

        viewModel.state.test {
            skipItems(1) // initial loading state
            repository.emit(group("a", 230_00), group("b", -1_450_00), group("c", 0))

            val state = awaitItem()
            assertFalse(state.isLoading)
            assertEquals(
                listOf(
                    BalanceUi.YouAreOwed("+UAH 23000"),
                    BalanceUi.YouOwe("−UAH 145000"),
                    BalanceUi.Settled,
                ),
                state.groups.map { it.balance },
            )
        }
    }

    @Test
    fun emptyListIsEmptyState() = runTest {
        val viewModel = createViewModel()

        repository.emit()

        assertTrue(viewModel.state.value.isEmpty)
    }

    @Test
    fun followsRepositoryUpdates() = runTest {
        val viewModel = createViewModel()

        repository.emit(group("a", 0))
        repository.emit(group("a", 0), group("b", 0))

        assertEquals(listOf("a", "b"), viewModel.state.value.groups.map { it.id })
    }

    @Test
    fun clickOnGroupEmitsComingSoonEffect() = runTest {
        val viewModel = createViewModel()
        repository.emit(group("lviv", 0, name = "Weekend in Lviv"))

        viewModel.effects.test {
            viewModel.onIntent(GroupsIntent.GroupClicked("lviv"))
            assertEquals(GroupsEffect.ShowGroupDetailsComingSoon("Weekend in Lviv"), awaitItem())
        }
    }

    @Test
    fun clickOnUnknownGroupIsIgnored() = runTest {
        val viewModel = createViewModel()
        repository.emit(group("lviv", 0))

        viewModel.effects.test {
            viewModel.onIntent(GroupsIntent.GroupClicked("missing"))
            expectNoEvents()
        }
    }

    private fun group(id: String, balanceMinor: Long, name: String = "Group $id") = Group(
        id = GroupId(id),
        name = name,
        currency = Currency.UAH,
        myBalance = Money(balanceMinor, Currency.UAH),
        memberCount = 2,
    )
}

/** A fake, not a mock: real behavior (a stream of lists), controlled by the test. */
private class FakeGroupRepository : GroupRepository {
    private val groups = MutableSharedFlow<List<Group>>(replay = 1)

    override fun observeGroups(): Flow<List<Group>> = groups

    suspend fun emit(vararg items: Group) = groups.emit(items.toList())
}

/** Stable, locale-independent output so assertions don't depend on the machine's locale data. */
private object FakeMoneyFormatter : MoneyFormatter {
    override fun formatAbsolute(money: Money): String {
        val minor = money.amountMinor
        return "${money.currency.code} ${if (minor < 0) -minor else minor}"
    }
}
