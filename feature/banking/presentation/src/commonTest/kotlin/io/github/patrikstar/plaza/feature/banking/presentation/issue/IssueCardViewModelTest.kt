package io.github.patrikstar.plaza.feature.banking.presentation.issue

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.banking.domain.CardNetwork
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.testing.EVERYDAY
import io.github.patrikstar.plaza.feature.banking.presentation.testing.FakeBankingRepository
import io.github.patrikstar.plaza.feature.banking.presentation.testing.Home
import io.github.patrikstar.plaza.feature.banking.presentation.testing.TRAVEL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IssueCardViewModelTest : MainDispatcherTest() {

    private val repository = FakeBankingRepository().apply { accounts.value = listOf(EVERYDAY, TRAVEL) }
    private val navigator = Navigator(Home).apply {
        navigate(BankingRoute.Overview)
        navigate(BankingRoute.IssueCard)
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
        assertEquals(BankingRoute.Overview, navigator.current)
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
        assertEquals(BankingRoute.IssueCard, navigator.current)
        viewModel.onIntent(IssueCardIntent.IssueClicked)

        assertEquals(2, repository.issued.size)
        assertEquals(1, repository.issued.distinct().size)
        assertEquals(BankingRoute.Overview, navigator.current)
    }

    @Test
    fun theChoiceStaysWhenTheAccountsChange() {
        viewModel.onIntent(IssueCardIntent.AccountSelected(TRAVEL.id.value))

        repository.accounts.value = listOf(TRAVEL, EVERYDAY)

        assertEquals(TRAVEL.id.value, state.accountId)
    }
}
