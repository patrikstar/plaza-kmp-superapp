package io.github.patrikstar.plaza.feature.split.presentation.addmember

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.Member
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.presentation.NameError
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
class AddMemberViewModelTest {

    private val repository = FakeGroupRepository()
    private val navigator = Navigator(SplitRoute.Groups).apply {
        navigate(SplitRoute.GroupDetails("berlin"))
        navigate(SplitRoute.AddMember("berlin"))
    }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun loadedViewModel(groupId: String = "berlin"): AddMemberViewModel {
        repository.emitDetails(berlin())
        return AddMemberViewModel(groupId, repository, navigator)
    }

    @Test
    fun isLoadingUntilGroupArrives() {
        val state = AddMemberViewModel("berlin", repository, navigator).state.value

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
        val viewModel = loadedViewModel(groupId = "missing")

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
