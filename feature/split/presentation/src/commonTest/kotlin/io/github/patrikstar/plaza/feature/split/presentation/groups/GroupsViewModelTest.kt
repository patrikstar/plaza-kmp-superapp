package io.github.patrikstar.plaza.feature.split.presentation.groups

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.presentation.ContentError
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.ScreenOverlays
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.Invitation
import io.github.patrikstar.plaza.feature.split.domain.InvitationId
import io.github.patrikstar.plaza.feature.split.domain.LostChanges
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitBadge
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.presentation.testing.FakeGroupRepository
import io.github.patrikstar.plaza.feature.split.presentation.testing.FakeMembershipRepository
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class GroupsViewModelTest : MainDispatcherTest() {

    private val repository = FakeGroupRepository()
    private val membership = FakeMembershipRepository()
    private val navigator = Navigator(SplitRoute.Groups)

    private fun createViewModel() = GroupsViewModel(repository, membership, FakeMoneyFormatter, navigator)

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
    fun anInvitationCanBeAnswered() = runTest {
        val viewModel = createViewModel()
        repository.emit()
        assertTrue(viewModel.state.value.isEmpty)
        membership.invitations.value = listOf(Invitation(InvitationId("i"), "Trip", "Olena", memberCount = 3))
        assertEquals(listOf(InvitationItem("i", "Trip", "Olena", 3)), viewModel.state.value.invitations)
        assertFalse(viewModel.state.value.isEmpty)

        viewModel.onIntent(GroupsIntent.AcceptInvitationClicked("i"))
        viewModel.onIntent(GroupsIntent.DeclineInvitationClicked("i"))
        viewModel.onIntent(GroupsIntent.AcceptInvitationClicked("gone"))

        assertEquals(listOf("accept i", "decline i"), membership.calls)
    }

    @Test
    fun anInvitationIsNotAnsweredOffline() = runTest {
        val viewModel = createViewModel()
        repository.emit()
        membership.invitations.value = listOf(Invitation(InvitationId("i"), "Trip", "Olena", memberCount = 3))
        membership.error = AppError(CommonErrorCodes.UNKNOWN)

        viewModel.onIntent(GroupsIntent.AcceptInvitationClicked("i"))

        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)
        assertEquals(1, viewModel.state.value.invitations.size)
    }

    @Test
    fun theBadgeCountsInvitations() = runTest {
        membership.invitations.value = listOf(Invitation(InvitationId("i"), "Trip", "Olena", memberCount = 3))

        assertEquals(1, SplitBadge(membership).count.first())
    }

    @Test
    fun lostChangesAreShownUntilTheyAreSeen() = runTest {
        val viewModel = createViewModel()
        repository.emit(group("a", 0))
        repository.lostChanges.value = LostChanges(GroupId("b"), "Berlin", isGroupGone = true)
        assertEquals(LostChangesUi("Berlin", isGroupGone = true), viewModel.state.value.lostChanges)

        viewModel.onIntent(GroupsIntent.LostChangesSeen)

        assertNull(viewModel.state.value.lostChanges)
    }

    @Test
    fun aGroupWithUnsentChangesIsMarked() = runTest {
        val viewModel = createViewModel()

        repository.emit(group("a", 0).copy(hasUnsentChanges = true), group("b", 0))

        assertEquals(listOf(true, false), viewModel.state.value.groups.map { it.isUnsent })
    }

    @Test
    fun totalsAddUpPerCurrency() = runTest {
        val viewModel = createViewModel()

        repository.emit(
            group("a", 230_00),
            group("b", 20_00),
            group("c", 5_00, currency = Currency.EUR),
            group("d", -10_00),
            group("e", 0),
        )

        val state = viewModel.state.value
        assertEquals(listOf("UAH 25000", "EUR 500"), state.owedToMe)
        assertEquals(listOf("UAH 1000"), state.owedByMe)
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
    fun failedLoadIsAnInlineErrorOnTheRootScreen() {
        repository.observeGroupsError = IllegalStateException("boom")

        val viewModel = createViewModel()

        assertTrue(viewModel.state.value.isLoading)
        assertEquals(ContentError(CommonErrorCodes.UNKNOWN), viewModel.overlays.value.contentError)
        assertNull(viewModel.overlays.value.dialog)
    }

    @Test
    fun retryAfterFailedLoadShowsGroups() = runTest {
        repository.observeGroupsError = IllegalStateException("boom")
        repository.emit(group("a", 0))
        val viewModel = createViewModel()

        repository.observeGroupsError = null
        viewModel.onContentRetry()

        assertEquals(listOf("a"), viewModel.state.value.groups.map { it.id })
        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
    }

    @Test
    fun clickOnGroupOpensDetails() = runTest {
        val viewModel = createViewModel()
        repository.emit(group("lviv", 0))

        viewModel.onIntent(GroupsIntent.GroupClicked("lviv"))

        assertEquals(listOf(SplitRoute.Groups, SplitRoute.GroupDetails("lviv")), navigator.backStack.value)
    }

    @Test
    fun clickOnUnknownGroupIsIgnored() = runTest {
        val viewModel = createViewModel()
        repository.emit(group("lviv", 0))

        viewModel.onIntent(GroupsIntent.GroupClicked("missing"))

        assertEquals(listOf(SplitRoute.Groups), navigator.backStack.value)
    }

    @Test
    fun createGroupClickOpensSheet() {
        createViewModel().onIntent(GroupsIntent.CreateGroupClicked)

        assertEquals(listOf(SplitRoute.Groups, SplitRoute.CreateGroup()), navigator.backStack.value)
    }

    @Test
    fun backReturnsToTheScreenBelow() {
        navigator.replaceAll(listOf(Home, SplitRoute.Groups))
        val viewModel = createViewModel()

        viewModel.onIntent(GroupsIntent.BackClicked)

        assertEquals(listOf<Route>(Home), navigator.backStack.value)
    }

    /** Stands in for the shell's Home, which Split doesn't know. */
    private data object Home : Route

    private fun group(id: String, balanceMinor: Long, currency: Currency = Currency.UAH) = Group(
        id = GroupId(id),
        name = "Group $id",
        currency = currency,
        myBalance = Money(balanceMinor, currency),
        memberCount = 2,
    )
}
