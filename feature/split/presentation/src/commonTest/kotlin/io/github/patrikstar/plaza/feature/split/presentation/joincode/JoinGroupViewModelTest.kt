package io.github.patrikstar.plaza.feature.split.presentation.joincode

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.split.domain.FreeName
import io.github.patrikstar.plaza.feature.split.domain.JoinOffer
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.SplitErrorCodes
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.presentation.testing.FakeJoinCodeRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi

@OptIn(ExperimentalCoroutinesApi::class)
class JoinGroupViewModelTest : MainDispatcherTest() {

    private val codes = FakeJoinCodeRepository().apply { offer = trip }
    private val navigator = Navigator(SplitRoute.Groups).apply { navigate(SplitRoute.JoinGroup("secret")) }

    private fun createViewModel() = JoinGroupViewModel("secret", codes, navigator)

    @Test
    fun whoIAmIsAskedBeforeJoining() {
        val viewModel = createViewModel()
        val state = viewModel.state.value
        assertEquals(listOf(FreeNameItem("anna", "Anna"), FreeNameItem("dima", "Dima")), state.names)
        assertFalse(state.canJoin)
        viewModel.onIntent(JoinGroupIntent.JoinClicked)
        assertEquals(emptyList(), codes.calls)

        viewModel.onIntent(JoinGroupIntent.Chosen(WhoAmI.Name("dima")))
        viewModel.onIntent(JoinGroupIntent.JoinClicked)

        assertEquals(listOf("join secret as dima"), codes.calls)
        assertEquals(listOf(SplitRoute.Groups, SplitRoute.GroupDetails("trip")), navigator.backStack.value)
    }

    @Test
    fun somebodyNewIsNobodyOfTheNames() {
        val viewModel = createViewModel()

        viewModel.onIntent(JoinGroupIntent.Chosen(WhoAmI.NewHere))
        viewModel.onIntent(JoinGroupIntent.JoinClicked)

        assertEquals(listOf("join secret as null"), codes.calls)
    }

    @Test
    fun withoutNamesThereIsNoQuestion() {
        codes.offer = trip.copy(names = emptyList())

        assertTrue(createViewModel().state.value.canJoin)
    }

    @Test
    fun myOwnGroupJustOpens() {
        codes.offer = trip.copy(isMember = true)

        createViewModel()

        assertEquals(SplitRoute.GroupDetails("trip"), navigator.current)
    }

    @Test
    fun aNameThatWasJustTakenIsAskedForAgain() {
        val viewModel = createViewModel()
        viewModel.onIntent(JoinGroupIntent.Chosen(WhoAmI.Name("dima")))
        codes.offer = trip.copy(names = trip.names.take(1))
        codes.joinError = AppError(SplitErrorCodes.MEMBER_TAKEN)

        viewModel.onIntent(JoinGroupIntent.JoinClicked)

        val state = viewModel.state.value
        assertEquals(listOf("anna"), state.names.map { it.memberId })
        assertNull(state.choice)
        assertTrue(state.isNameTaken)
        viewModel.onIntent(JoinGroupIntent.Chosen(WhoAmI.NewHere))
        assertFalse(viewModel.state.value.isNameTaken)
    }

    @Test
    fun aCodeThatHasEndedSaysSo() {
        codes.offer = null
        assertTrue(createViewModel().state.value.hasEnded)

        codes.offer = trip.copy(names = emptyList())
        val viewModel = createViewModel()
        codes.joinError = AppError(SplitErrorCodes.CODE_ENDED)
        viewModel.onIntent(JoinGroupIntent.JoinClicked)

        assertTrue(viewModel.state.value.hasEnded)
        assertFalse(viewModel.state.value.canJoin)
    }

    @Test
    fun otherErrorsCanBeTriedAgain() {
        codes.error = AppError(CommonErrorCodes.UNKNOWN)
        assertIs<ScreenDialog.LoadFailed>(createViewModel().overlays.value.dialog)

        codes.error = null
        codes.offer = trip.copy(names = emptyList())
        val viewModel = createViewModel()
        codes.joinError = AppError(CommonErrorCodes.UNKNOWN)
        viewModel.onIntent(JoinGroupIntent.JoinClicked)
        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)

        codes.joinError = null
        viewModel.onIntent(JoinGroupIntent.JoinClicked)
        assertEquals(SplitRoute.GroupDetails("trip"), navigator.current)
    }

    private companion object {
        val trip = JoinOffer(
            groupName = "Trip",
            invitedBy = "Olena",
            memberCount = 3,
            names = listOf(FreeName(MemberId("anna"), "Anna"), FreeName(MemberId("dima"), "Dima")),
            isMember = false,
        )
    }
}
