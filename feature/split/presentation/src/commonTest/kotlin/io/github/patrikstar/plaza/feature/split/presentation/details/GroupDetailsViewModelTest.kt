package io.github.patrikstar.plaza.feature.split.presentation.details

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.ScreenDialogAction
import io.github.patrikstar.plaza.core.presentation.ScreenOverlays
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.split.domain.Expense
import io.github.patrikstar.plaza.feature.split.domain.ExpenseId
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.LostChanges
import io.github.patrikstar.plaza.feature.split.domain.Member
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.MemberRemoval
import io.github.patrikstar.plaza.feature.split.domain.Settlement
import io.github.patrikstar.plaza.feature.split.domain.SettlementId
import io.github.patrikstar.plaza.feature.split.domain.Split
import io.github.patrikstar.plaza.feature.split.presentation.groups.BalanceUi
import io.github.patrikstar.plaza.feature.split.presentation.navigation.MoveExpensesToBudget
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.presentation.testing.FakeGroupRepository
import io.github.patrikstar.plaza.feature.split.presentation.testing.FakeMembershipRepository
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class GroupDetailsViewModelTest : MainDispatcherTest() {

    private val repository = FakeGroupRepository()
    private val membership = FakeMembershipRepository()
    private val navigator = Navigator(SplitRoute.Groups)
    private val movedToBudget = mutableListOf<String>()
    private val moveExpensesToBudget = MoveExpensesToBudget { movedToBudget += it }

    private fun createViewModel(groupId: String = "lviv") =
        GroupDetailsViewModel(groupId, repository, membership, FakeMoneyFormatter, navigator, moveExpensesToBudget)

    @Test
    fun isLoadingUntilRepositoryEmits() {
        val state = createViewModel().state.value

        assertTrue(state.isLoading)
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
                ExpenseItem("e2", "Dinner", "UAH 268000", PersonUi.Member("Olena")),
                ExpenseItem("e1", "Hotel", "UAH 160000", PersonUi.You),
            ),
            state.expenses,
        )
    }

    @Test
    fun whatWasNotSentIsMarked() = runTest {
        val viewModel = createViewModel()
        val details = lviv()

        repository.emitDetails(
            details.copy(expenses = details.expenses.mapIndexed { index, it -> it.copy(isUnsent = index == 0) }),
        )

        assertEquals(listOf(true, false), viewModel.state.value.expenses.map { it.isUnsent })
    }

    @Test
    fun onlyChangesLostInThisGroupAreShown() = runTest {
        val viewModel = createViewModel()
        repository.emitDetails(lviv())
        repository.lostChanges.value = LostChanges(GroupId("berlin"), "Berlin", isGroupGone = false)
        assertFalse(viewModel.state.value.hasLostChanges)

        repository.lostChanges.value = LostChanges(GroupId("lviv"), "Weekend in Lviv", isGroupGone = false)
        assertTrue(viewModel.state.value.hasLostChanges)

        viewModel.onIntent(GroupDetailsIntent.LostChangesSeen)
        assertFalse(viewModel.state.value.hasLostChanges)
    }

    @Test
    fun membersAreMeFirstThenByName() = runTest {
        val viewModel = createViewModel()

        repository.emitDetails(lviv())

        assertEquals(listOf("me", "andrii", "olena"), viewModel.state.value.members.map { it.id })
        assertEquals(listOf(true, false, false), viewModel.state.value.members.map { it.isMe })
    }

    @Test
    fun unknownGroupShowsNotFoundOverSkeleton() = runTest {
        val viewModel = createViewModel(groupId = "missing")

        repository.emitDetails(lviv())

        assertTrue(viewModel.state.value.isLoading)
        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)
    }

    @Test
    fun backFromNotFoundPopsScreen() = runTest {
        navigator.navigate(SplitRoute.GroupDetails("missing"))
        val viewModel = createViewModel(groupId = "missing")
        repository.emitDetails(lviv())

        viewModel.onDialogAction(ScreenDialog.NotFound, ScreenDialogAction.Back)

        assertEquals(listOf(SplitRoute.Groups), navigator.backStack.value)
        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
    }

    @Test
    fun failedLoadShowsBlockingDialogWithBack() {
        repository.observeDetailsError = IllegalStateException("boom")

        val viewModel = createViewModel()

        assertTrue(viewModel.state.value.isLoading)
        val expected = ScreenDialog.LoadFailed(CommonErrorCodes.UNKNOWN, canGoBack = true)
        assertEquals(expected, viewModel.overlays.value.dialog)
    }

    @Test
    fun retryAfterFailedLoadShowsGroup() = runTest {
        repository.observeDetailsError = IllegalStateException("boom")
        repository.emitDetails(lviv())
        val viewModel = createViewModel()

        repository.observeDetailsError = null
        viewModel.onDialogAction(viewModel.overlays.value.dialog!!, ScreenDialogAction.Retry)

        assertEquals("Weekend in Lviv", viewModel.state.value.name)
        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
    }

    @Test
    fun groupWithoutExpensesHasNoExpensesState() = runTest {
        val viewModel = createViewModel()

        repository.emitDetails(lviv(expenses = emptyList()))

        assertTrue(viewModel.state.value.hasNoExpenses)
    }

    @Test
    fun moveToBudgetOpensBudgetImportForThisGroup() = runTest {
        val viewModel = createViewModel()
        repository.emitDetails(lviv())

        assertTrue(viewModel.state.value.canMoveToBudget)
        viewModel.onIntent(GroupDetailsIntent.MoveToBudgetClicked)

        assertEquals(listOf("lviv"), movedToBudget)
    }

    @Test
    fun moveToBudgetIsIgnoredWithoutExpenses() = runTest {
        val viewModel = createViewModel()
        repository.emitDetails(lviv(expenses = emptyList()))

        assertFalse(viewModel.state.value.canMoveToBudget)
        viewModel.onIntent(GroupDetailsIntent.MoveToBudgetClicked)

        assertTrue(movedToBudget.isEmpty())
    }

    @Test
    fun groupDeletedWhileOpenShowsNotFound() = runTest {
        val viewModel = createViewModel()
        repository.emitDetails(lviv())

        repository.emitDetails()

        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)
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

    @Test
    fun onlyMembersStillInTheGroupAreListedAndOthersCanBeRemoved() = runTest {
        val viewModel = createViewModel()
        val details = lviv()

        repository.emitDetails(
            details.copy(
                group = details.group.copy(memberCount = 2),
                members = details.members.map { if (it.id == MemberId("andrii")) it.copy(isRemoved = true) else it },
            ),
        )

        val members = viewModel.state.value.members
        assertEquals(listOf("me", "olena"), members.map { it.id })
        assertEquals(listOf(false, true), members.map { it.canRemove })
    }

    @Test
    fun removeAsksFirstThenRemoves() = runTest {
        val viewModel = createViewModel()
        repository.emitDetails(lviv())

        viewModel.onIntent(GroupDetailsIntent.RemoveMemberClicked("olena"))
        assertEquals(GroupDetailsDialog.ConfirmRemoveMember("olena", "Olena"), viewModel.overlays.value.dialog)
        assertTrue(repository.removedMembers.isEmpty())

        viewModel.onIntent(GroupDetailsIntent.RemoveMemberConfirmed("olena", RemovedMemberShares.Redistribute))
        assertEquals(
            listOf(Triple(GroupId("lviv"), MemberId("olena"), MemberRemoval.RedistributeShares)),
            repository.removedMembers,
        )
        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
    }

    @Test
    fun meCannotBeOfferedForRemoval() = runTest {
        val viewModel = createViewModel()
        repository.emitDetails(lviv())

        viewModel.onIntent(GroupDetailsIntent.RemoveMemberClicked("me"))

        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
    }

    @Test
    fun failedRemovalShowsError() = runTest {
        val viewModel = createViewModel()
        repository.emitDetails(lviv())
        repository.writeError = AppError(CommonErrorCodes.UNKNOWN)

        viewModel.onIntent(GroupDetailsIntent.RemoveMemberConfirmed("olena", RemovedMemberShares.Keep))

        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)
    }

    @Test
    fun addMemberClickOpensSheet() {
        navigator.navigate(SplitRoute.GroupDetails("lviv"))
        val viewModel = createViewModel()

        viewModel.onIntent(GroupDetailsIntent.AddMemberClicked)

        assertEquals(SplitRoute.AddMember("lviv"), navigator.current)
    }

    @Test
    fun expenseClickOpensItForEditing() = runTest {
        navigator.navigate(SplitRoute.GroupDetails("lviv"))
        val viewModel = createViewModel()
        repository.emitDetails(lviv())

        viewModel.onIntent(GroupDetailsIntent.ExpenseClicked("e2"))
        assertEquals(SplitRoute.EditExpense("lviv", "e2"), navigator.current)
    }

    @Test
    fun clickOnUnknownExpenseIsIgnored() = runTest {
        navigator.navigate(SplitRoute.GroupDetails("lviv"))
        val viewModel = createViewModel()
        repository.emitDetails(lviv())

        viewModel.onIntent(GroupDetailsIntent.ExpenseClicked("gone"))
        assertEquals(SplitRoute.GroupDetails("lviv"), navigator.current)
    }

    @Test
    fun showsEveryMembersBalanceAndWhoPaysWhom() = runTest {
        val viewModel = createViewModel()

        repository.emitDetails(lviv())

        // Hotel 1 600,00 (me) and dinner 2 680,00 (Olena) for three; the payer takes the remainder.
        val state = viewModel.state.value
        assertEquals(
            listOf(
                BalanceUi.YouAreOwed("+UAH 17333"),
                BalanceUi.YouOwe("\u2212UAH 142666"),
                BalanceUi.YouAreOwed("+UAH 125333"),
            ),
            state.members.map { it.balance },
        )
        assertEquals(
            listOf(
                TransferItem("andrii", PersonUi.Member("Andrii"), "olena", PersonUi.Member("Olena"), "UAH 125333"),
                TransferItem("andrii", PersonUi.Member("Andrii"), "me", PersonUi.You, "UAH 17333"),
            ),
            state.transfers,
        )
    }

    @Test
    fun settledGroupHasNoTransfers() = runTest {
        val viewModel = createViewModel()

        repository.emitDetails(lviv(expenses = emptyList()))

        assertTrue(viewModel.state.value.transfers.isEmpty())
        assertTrue(viewModel.state.value.members.all { it.balance == BalanceUi.Settled })
    }

    @Test
    fun transferClickOpensSettleUp() = runTest {
        navigator.navigate(SplitRoute.GroupDetails("lviv"))
        val viewModel = createViewModel()
        repository.emitDetails(lviv())

        viewModel.onIntent(GroupDetailsIntent.TransferClicked("andrii", "me"))
        assertEquals(SplitRoute.SettleUp("lviv", "andrii", "me"), navigator.current)
    }

    @Test
    fun clickOnTransferNotInThePlanIsIgnored() = runTest {
        navigator.navigate(SplitRoute.GroupDetails("lviv"))
        val viewModel = createViewModel()
        repository.emitDetails(lviv())

        viewModel.onIntent(GroupDetailsIntent.TransferClicked("me", "andrii"))
        assertEquals(SplitRoute.GroupDetails("lviv"), navigator.current)
    }

    @Test
    fun settlementsAreListedAndCountInTheBalances() = runTest {
        val viewModel = createViewModel()

        repository.emitDetails(
            lviv(
                settlements = listOf(
                    Settlement(SettlementId("s1"), MemberId("andrii"), MemberId("me"), Money(173_33, Currency.UAH)),
                ),
            ),
        )

        val state = viewModel.state.value
        assertEquals(
            listOf(SettlementItem("s1", PersonUi.Member("Andrii"), PersonUi.You, "UAH 17333")),
            state.settlements,
        )
        assertEquals(BalanceUi.Settled, state.members.first { it.isMe }.balance)
        assertEquals(listOf("olena"), state.transfers.map { it.toId })
    }

    private fun GroupDetails.withMember(id: String, change: Member.() -> Member) =
        copy(members = members.map { if (it.id == MemberId(id)) it.change() else it })

    @Test
    fun aNameCanBeInvitedAndAnInvitationTakenBack() = runTest {
        navigator.navigate(SplitRoute.GroupDetails("lviv"))
        val viewModel = createViewModel()
        repository.emitDetails(lviv().withMember("olena") { copy(invitedBy = MemberId("me")) })
        assertEquals(
            listOf(MemberStatus.Owner, MemberStatus.NameOnly, MemberStatus.Invited),
            viewModel.state.value.members.map { it.status },
        )

        viewModel.onIntent(GroupDetailsIntent.WithdrawInvitationClicked("olena"))
        assertEquals(GroupDetailsDialog.ConfirmWithdraw("olena", "Olena"), viewModel.overlays.value.dialog)
        viewModel.onIntent(GroupDetailsIntent.WithdrawInvitationConfirmed("olena"))
        assertEquals(listOf("withdraw olena"), membership.calls)

        viewModel.onIntent(GroupDetailsIntent.InviteMemberClicked("olena"))
        assertEquals(SplitRoute.GroupDetails("lviv"), navigator.current)
        viewModel.onIntent(GroupDetailsIntent.InviteMemberClicked("andrii"))
        assertEquals(SplitRoute.InviteMember("lviv", "andrii"), navigator.current)
    }

    @Test
    fun whoeverIsNotTheOwnerRemovesNobody() = runTest {
        val viewModel = createViewModel()

        repository.emitDetails(
            lviv().withMember("me") { copy(isOwner = false) }
                .withMember("olena") { copy(hasAccount = true, isOwner = true) }
                .withMember("andrii") { copy(invitedBy = MemberId("olena")) },
        )

        val members = viewModel.state.value.members
        assertEquals(listOf(MemberStatus.Joined, MemberStatus.Invited, MemberStatus.Owner), members.map { it.status })
        assertTrue(members.none { it.canRemove || it.canWithdraw })
    }

    @Test
    fun leavingGoesBackWithoutSayingThatTheGroupIsGone() = runTest {
        navigator.navigate(SplitRoute.GroupDetails("lviv"))
        val viewModel = createViewModel()
        repository.emitDetails(lviv())
        membership.onCall = { repository.emitDetails() }

        viewModel.onIntent(GroupDetailsIntent.LeaveClicked)
        assertEquals(
            GroupDetailsDialog.ConfirmLeave(BalanceUi.YouAreOwed("+UAH 23000"), endsGroup = true),
            viewModel.overlays.value.dialog,
        )
        viewModel.onIntent(GroupDetailsIntent.LeaveConfirmed)

        assertEquals(listOf("leave lviv"), membership.calls)
        assertEquals(SplitRoute.Groups, navigator.current)
        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
    }

    @Test
    fun whoeverCannotLeaveStaysOnTheScreen() = runTest {
        navigator.navigate(SplitRoute.GroupDetails("lviv"))
        val viewModel = createViewModel()
        repository.emitDetails(lviv().withMember("olena") { copy(hasAccount = true) })
        membership.error = AppError(CommonErrorCodes.UNKNOWN)

        viewModel.onIntent(GroupDetailsIntent.LeaveClicked)
        assertFalse((viewModel.overlays.value.dialog as GroupDetailsDialog.ConfirmLeave).endsGroup)
        viewModel.onIntent(GroupDetailsIntent.LeaveConfirmed)

        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)
        assertEquals(SplitRoute.GroupDetails("lviv"), navigator.current)
        repository.emitDetails()
        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialogs.last())
    }

    @Test
    fun onlyAPaymentMadeByHandCanBeDeleted() = runTest {
        val viewModel = createViewModel()
        val byHand = Settlement(SettlementId("cash"), MemberId("andrii"), MemberId("me"), Money(1_00, Currency.UAH))
        repository.emitDetails(
            lviv(settlements = listOf(byHand, byHand.copy(id = SettlementId("bank"), isBankPayment = true))),
        )
        assertEquals(listOf(true, false), viewModel.state.value.settlements.map { it.canDelete })

        viewModel.onIntent(GroupDetailsIntent.DeletePaymentClicked("bank"))
        assertEquals(ScreenOverlays.None, viewModel.overlays.value)

        viewModel.onIntent(GroupDetailsIntent.DeletePaymentClicked("cash"))
        assertEquals(GroupDetailsDialog.ConfirmDeletePayment("cash"), viewModel.overlays.value.dialog)
        viewModel.onIntent(GroupDetailsIntent.DeletePaymentConfirmed("cash"))
        assertEquals(listOf(SettlementId("cash")), repository.deletedSettlements)
        assertEquals(ScreenOverlays.None, viewModel.overlays.value)
    }

    @Test
    fun anExpenseSaysWhoChangedIt() = runTest {
        val viewModel = createViewModel()
        val details = lviv()

        repository.emitDetails(
            details.copy(
                expenses = details.expenses.zip(listOf("olena", "me")) { it, who ->
                    it.copy(changedBy = MemberId(who))
                },
            ),
        )

        assertEquals(
            listOf(PersonUi.Member("Olena"), PersonUi.You),
            viewModel.state.value.expenses.map { it.changedBy },
        )
    }

    private val everyone = listOf(MemberId("me"), MemberId("olena"), MemberId("andrii"))

    private fun lviv(
        expenses: List<Expense> = listOf(
            Expense(ExpenseId("e2"), "Dinner", Money(2_680_00, Currency.UAH), MemberId("olena"), Split.Equal(everyone)),
            Expense(ExpenseId("e1"), "Hotel", Money(1_600_00, Currency.UAH), MemberId("me"), Split.Equal(everyone)),
        ),
        settlements: List<Settlement> = emptyList(),
    ) = GroupDetails(
        group = Group(GroupId("lviv"), "Weekend in Lviv", Currency.UAH, Money(230_00, Currency.UAH), memberCount = 3),
        // Deliberately unsorted: the ViewModel orders them.
        members = listOf(
            Member(MemberId("olena"), "Olena", isMe = false),
            Member(MemberId("me"), "Dmytro", isMe = true, hasAccount = true, isOwner = true),
            Member(MemberId("andrii"), "Andrii", isMe = false),
        ),
        expenses = expenses,
        settlements = settlements,
    )
}
