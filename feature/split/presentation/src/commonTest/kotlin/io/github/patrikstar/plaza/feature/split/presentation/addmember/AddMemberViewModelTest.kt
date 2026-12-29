package io.github.patrikstar.plaza.feature.split.presentation.addmember

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.Member
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.SplitErrorCodes
import io.github.patrikstar.plaza.feature.split.presentation.NameError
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
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class AddMemberViewModelTest : MainDispatcherTest() {

    private val repository = FakeGroupRepository()
    private val membership = FakeMembershipRepository()
    private val navigator = Navigator(SplitRoute.Groups).apply {
        navigate(SplitRoute.GroupDetails("berlin"))
        navigate(SplitRoute.AddMember("berlin"))
    }

    private fun createViewModel(route: SplitRoute.MemberForm = SplitRoute.AddMember("berlin")) =
        AddMemberViewModel(route, repository, membership, navigator)

    private suspend fun loadedViewModel(
        route: SplitRoute.MemberForm = SplitRoute.AddMember("berlin"),
    ): AddMemberViewModel {
        repository.emitDetails(berlin())
        return createViewModel(route)
    }

    @Test
    fun isLoadingUntilGroupArrives() {
        val state = createViewModel().state.value

        assertTrue(state.isLoading)
        assertFalse(state.canSave)
    }

    @Test
    fun nameOfAMemberStillInTheGroupIsADuplicate() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onIntent(AddMemberIntent.NameChanged(" anna "))
        assertEquals(NameError.Duplicate, viewModel.state.value.nameError)
        assertFalse(viewModel.state.value.canSave)

        // Removed members and my own name don't block a new member.
        viewModel.onIntent(AddMemberIntent.NameChanged("Kyrylo"))
        assertNull(viewModel.state.value.nameError)
        viewModel.onIntent(AddMemberIntent.NameChanged("Dmytro"))
        assertNull(viewModel.state.value.nameError)
        assertTrue(viewModel.state.value.canSave)
    }

    @Test
    fun saveAddsTrimmedNameAndClosesSheet() = runTest {
        val viewModel = loadedViewModel()
        viewModel.onIntent(AddMemberIntent.NameChanged(" Bohdan "))

        viewModel.onIntent(AddMemberIntent.SaveClicked)

        assertEquals(listOf(GroupId("berlin") to "Bohdan"), repository.addedMembers)
        assertEquals(SplitRoute.GroupDetails("berlin"), navigator.current)
        assertTrue(membership.calls.isEmpty())
    }

    @Test
    fun anEmailInvitesTheNewMember() = runTest {
        val viewModel = loadedViewModel()
        viewModel.onIntent(AddMemberIntent.NameChanged("Bohdan"))
        viewModel.onIntent(AddMemberIntent.EmailChanged(" bohdan@example.com "))

        viewModel.onIntent(AddMemberIntent.SaveClicked)

        assertEquals(listOf("invite new-1 bohdan@example.com"), membership.calls)
        assertEquals(SplitRoute.GroupDetails("berlin"), navigator.current)
    }

    @Test
    fun aMistypedEmailAddsNobody() = runTest {
        val viewModel = loadedViewModel()
        viewModel.onIntent(AddMemberIntent.NameChanged("Bohdan"))
        viewModel.onIntent(AddMemberIntent.EmailChanged("bohdan"))

        viewModel.onIntent(AddMemberIntent.SaveClicked)

        assertEquals(InviteEmailError.InvalidFormat, viewModel.state.value.emailError)
        assertTrue(repository.addedMembers.isEmpty())
    }

    @Test
    fun afterAFailedInvitationOnlyTheEmailIsTriedAgain() = runTest {
        val viewModel = loadedViewModel()
        viewModel.onIntent(AddMemberIntent.NameChanged("Bohdan"))
        viewModel.onIntent(AddMemberIntent.EmailChanged("nobody@example.com"))
        membership.error = AppError(SplitErrorCodes.PERSON_NOT_FOUND)
        viewModel.onIntent(AddMemberIntent.SaveClicked)
        assertEquals(InviteEmailError.NoAccount, viewModel.state.value.emailError)
        assertEquals("Bohdan", viewModel.state.value.invitedName)

        membership.error = null
        viewModel.onIntent(AddMemberIntent.EmailChanged("bohdan@example.com"))
        viewModel.onIntent(AddMemberIntent.SaveClicked)

        assertEquals(1, repository.addedMembers.size)
        assertEquals(listOf("invite new-1 bohdan@example.com"), membership.calls)
    }

    @Test
    fun aMemberWhoIsThereIsOnlyAskedForTheEmail() = runTest {
        val viewModel = loadedViewModel(SplitRoute.InviteMember("berlin", "anna"))
        assertEquals("Anna", viewModel.state.value.invitedName)

        viewModel.onIntent(AddMemberIntent.SaveClicked)
        assertEquals(InviteEmailError.Required, viewModel.state.value.emailError)

        viewModel.onIntent(AddMemberIntent.EmailChanged("anna@example.com"))
        viewModel.onIntent(AddMemberIntent.SaveClicked)
        assertEquals(listOf("invite anna anna@example.com"), membership.calls)
        assertTrue(repository.addedMembers.isEmpty())
    }

    @Test
    fun aRemovedMemberCannotBeInvited() = runTest {
        val viewModel = loadedViewModel(SplitRoute.InviteMember("berlin", "kyrylo"))

        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)
    }

    @Test
    fun emptySaveShowsErrorAndAddsNothing() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onIntent(AddMemberIntent.SaveClicked)

        assertEquals(NameError.Required, viewModel.state.value.nameError)
        assertTrue(repository.addedMembers.isEmpty())
    }

    @Test
    fun saveToDeletedGroupShowsNotFound() = runTest {
        val viewModel = loadedViewModel()
        viewModel.onIntent(AddMemberIntent.NameChanged("Bohdan"))
        repository.writeError = AppError(CommonErrorCodes.NOT_FOUND)

        viewModel.onIntent(AddMemberIntent.SaveClicked)

        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)
    }

    @Test
    fun unknownGroupShowsNotFound() = runTest {
        val viewModel = loadedViewModel(SplitRoute.AddMember("missing"))

        assertEquals(ScreenDialog.NotFound, viewModel.overlays.value.dialog)
    }

    private fun berlin() = GroupDetails(
        group = Group(GroupId("berlin"), "KotlinConf", Currency.EUR, Money.zero(Currency.EUR), memberCount = 2),
        members = listOf(
            Member(MemberId("me"), "Dmytro", isMe = true),
            Member(MemberId("anna"), "Anna", isMe = false),
            Member(MemberId("kyrylo"), "Kyrylo", isMe = false, isRemoved = true),
        ),
        expenses = emptyList(),
    )
}
