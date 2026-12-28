package io.github.patrikstar.plaza.feature.split.presentation.choosegroup

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.split.api.BankPayment
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.presentation.testing.FakeGroupRepository
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class ChooseGroupViewModelTest : MainDispatcherTest() {

    private val payment = BankPayment("p1", "Corner Bistro", uah(320_00))
    private val repository = FakeGroupRepository()
    private val navigator = Navigator(SplitRoute.Groups).apply { navigate(SplitRoute.ChooseGroup(payment)) }

    private fun viewModel() =
        ChooseGroupViewModel(SplitRoute.ChooseGroup(payment), repository, FakeMoneyFormatter, navigator)

    @Test
    fun showsThePaymentAndTheGroups() = runTest {
        val viewModel = viewModel()
        assertTrue(viewModel.state.value.isLoading)

        repository.emit(LVIV)

        assertEquals(
            ChooseGroupUiState(false, "Corner Bistro", "UAH 32000", listOf(ChooseGroupItem("lviv", "Lviv", 4))),
            viewModel.state.value,
        )
    }

    @Test
    fun theFormOfTheChosenGroupReplacesTheSheet() = runTest {
        repository.emit(LVIV)

        viewModel().onIntent(ChooseGroupIntent.GroupClicked("lviv"))

        assertEquals(listOf(SplitRoute.Groups, SplitRoute.AddExpense("lviv", payment)), navigator.backStack.value)
    }

    @Test
    fun aNewGroupKeepsThePayment() = runTest {
        repository.emit()
        val viewModel = viewModel()
        assertTrue(viewModel.state.value.hasNoGroups)

        viewModel.onIntent(ChooseGroupIntent.CreateGroupClicked)

        assertEquals(listOf(SplitRoute.Groups, SplitRoute.CreateGroup(payment)), navigator.backStack.value)
    }

    @Test
    fun closeClosesTheSheet() {
        viewModel().onIntent(ChooseGroupIntent.CloseClicked)

        assertEquals(SplitRoute.Groups, navigator.current)
    }

    private companion object {
        val LVIV = Group(GroupId("lviv"), "Lviv", Currency.UAH, uah(0), memberCount = 4)
    }
}
