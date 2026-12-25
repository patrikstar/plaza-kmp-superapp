package io.github.patrikstar.plaza.feature.accounts.presentation.issue

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.accounts.api.AccountsRoute
import io.github.patrikstar.plaza.feature.accounts.api.CardNetwork
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.EVERYDAY
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.FakeAccountsRepository
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.Home
import io.github.patrikstar.plaza.feature.accounts.presentation.testing.TRAVEL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IssueCardViewModelTest : MainDispatcherTest() {

    private val repository = FakeAccountsRepository().apply { accounts.value = listOf(EVERYDAY, TRAVEL) }
    private val navigator = Navigator(Home).apply {
        navigate(AccountsRoute.IssueCard)
    }

    // Not before the main dispatcher is replaced: it loads at once.
    private val viewModel by lazy { IssueCardViewModel(repository, navigator) }
    private val state get() = viewModel.state.value

    @Test
    fun issuesTheCardOnceAndCloses() {
        viewModel.onIntent(IssueCardIntent.AccountSelected(TRAVEL.id.value))
        viewModel.onIntent(IssueCardIntent.NetworkSelected("mastercard"))
        viewModel.onIntent(IssueCardIntent.NameChanged("  Online "))

        viewModel.onIntent(IssueCardIntent.IssueClicked)
        viewModel.onIntent(IssueCardIntent.IssueClicked)

        val card = repository.issued.single()
        assertEquals(
            Triple(TRAVEL.id, CardNetwork.Mastercard, "Online"),
            Triple(card.accountId, card.network, card.name),
        )
        assertEquals(Home, navigator.current)
    }

    @Test
    fun theFirstAccountAndNoNameAreEnough() {
        assertEquals(EVERYDAY.id.value, state.accountId)
        viewModel.onIntent(IssueCardIntent.NameChanged("  "))

        viewModel.onIntent(IssueCardIntent.IssueClicked)

        assertNull(repository.issued.single().name)
    }

    @Test
    fun aNameHasAtMostTwentyCharacters() {
        viewModel.onIntent(IssueCardIntent.NameChanged("a".repeat(21)))
        assertTrue(state.isNameTooLong)
        assertFalse(state.canIssue)

        viewModel.onIntent(IssueCardIntent.IssueClicked)
        assertEquals(0, repository.issued.size)

        viewModel.onIntent(IssueCardIntent.NameChanged("a".repeat(20)))
        assertTrue(state.canIssue)
    }

    @Test
    fun aRetryIssuesTheSameCard() {
        repository.issueOutcomes += Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))

        viewModel.onIntent(IssueCardIntent.IssueClicked)
        assertEquals(AccountsRoute.IssueCard, navigator.current)
        viewModel.onIntent(IssueCardIntent.IssueClicked)

        assertEquals(2, repository.issued.size)
        assertEquals(1, repository.issued.distinct().size)
        assertEquals(Home, navigator.current)
    }

    @Test
    fun theChoiceStaysWhenTheAccountsChange() {
        viewModel.onIntent(IssueCardIntent.AccountSelected(TRAVEL.id.value))

        repository.accounts.value = listOf(TRAVEL, EVERYDAY)

        assertEquals(TRAVEL.id.value, state.accountId)
    }
}
