package io.github.patrikstar.plaza.feature.split.presentation.joincode

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.Member
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.presentation.testing.FakeGroupRepository
import io.github.patrikstar.plaza.feature.split.presentation.testing.FakeJoinCodeRepository
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class GroupCodeViewModelTest : MainDispatcherTest() {

    private val repository = FakeGroupRepository()
    private val codes = FakeJoinCodeRepository()
    private val navigator = Navigator(SplitRoute.Groups).apply { navigate(SplitRoute.GroupCode("trip")) }

    private suspend fun createViewModel(isMine: Boolean = true): GroupCodeViewModel {
        val me = Member(MemberId("me"), "Dmytro", isMe = true, hasAccount = true, isOwner = isMine)
        val group = Group(GroupId("trip"), "Trip", Currency.EUR, Money(0, Currency.EUR), memberCount = 1)
        repository.emitDetails(GroupDetails(group, listOf(me), expenses = emptyList(), settlements = emptyList()))
        return GroupCodeViewModel("trip", repository, codes, navigator)
    }

    @Test
    fun theOwnerTurnsAllCodesOffAfterAQuestion() = runTest {
        val viewModel = createViewModel()
        assertEquals(
            GroupCodeUiState(isLoading = false, "Trip", "plaza://split/join/code-1", canTurnOff = true),
            viewModel.state.value,
        )

        viewModel.onIntent(GroupCodeIntent.TurnOffClicked)
        assertEquals(GroupCodeDialog.ConfirmTurnOff, viewModel.overlays.value.dialog)
        viewModel.onIntent(GroupCodeIntent.TurnOffConfirmed)

        assertEquals(listOf("create trip", "turn off trip"), codes.calls)
        assertEquals(SplitRoute.Groups, navigator.current)
    }

    @Test
    fun othersOnlyShowACode() = runTest {
        val viewModel = createViewModel(isMine = false)

        viewModel.onIntent(GroupCodeIntent.TurnOffClicked)

        assertEquals(false, viewModel.state.value.canTurnOff)
        assertNull(viewModel.overlays.value.dialog)
    }

    @Test
    fun aCodeNeedsTheNetwork() = runTest {
        codes.error = AppError(ClientErrorCodes.NO_CONNECTION)

        assertIs<ScreenDialog.LoadFailed>(createViewModel().overlays.value.dialog)
    }
}
