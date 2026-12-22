package io.github.patrikstar.plaza.feature.banking.presentation.overview

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.testing.EVERYDAY
import io.github.patrikstar.plaza.feature.banking.presentation.testing.FakeBankingRepository
import io.github.patrikstar.plaza.feature.banking.presentation.testing.Home
import io.github.patrikstar.plaza.feature.banking.presentation.testing.SAVINGS
import io.github.patrikstar.plaza.feature.banking.presentation.testing.TRAVEL
import io.github.patrikstar.plaza.feature.banking.presentation.testing.VISA
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatus
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatusSource
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow

class OverviewViewModelTest : MainDispatcherTest() {

    private val repository = FakeBankingRepository()
    private val navigator = Navigator(Home).apply { navigate(BankingRoute.Overview) }

    private val identity = MutableStateFlow(IdentityStatus.Confirmed)
    private var checksOpened = 0

    private fun viewModel(status: Flow<IdentityStatus> = identity) = OverviewViewModel(
        repository,
        object : IdentityStatusSource {
            override val status = status
        },
        FakeMoneyFormatter,
        navigator,
    ) { checksOpened++ }

    @Test
    fun showsCardsMaskedWithTheirAccountAndEveryAccount() {
        val state = viewModel().state.value

        val card = state.cards.single()
        assertEquals("•••• 1111", card.face.number)
        assertEquals("•••", card.face.cvv)
        assertEquals("08/29", card.face.expiry)
        assertEquals("Everyday", card.accountName)
        assertEquals("UAH 1000000", card.balance)
        assertEquals(listOf("Everyday", "Travel", "Savings"), state.accounts.map { it.name })
        assertEquals("UA90 … 6789", state.accounts.first().iban)
        assertEquals(listOf(1, 0, 0), state.accounts.map { it.cardCount })
        assertTrue(state.canTransfer)
    }

    @Test
    fun aChangeShowsAtOnce() {
        val viewModel = viewModel()

        repository.cards.value = listOf(VISA.copy(isFrozen = true))

        assertTrue(viewModel.state.value.cards.single().face.isFrozen)
    }

    @Test
    fun opensACardAnAccountAndATransfer() {
        val viewModel = viewModel()

        viewModel.onIntent(OverviewIntent.CardClicked(VISA.id.value))
        assertEquals(BankingRoute.CardDetails("visa"), navigator.current)

        viewModel.onIntent(OverviewIntent.AccountClicked(SAVINGS.id.value))
        assertEquals(BankingRoute.AccountHistory("savings"), navigator.current)

        viewModel.onIntent(OverviewIntent.TransferClicked)
        assertEquals(BankingRoute.Transfer(), navigator.current)
    }

    @Test
    fun isEmptyOnlyWithoutAccounts() {
        val viewModel = viewModel()
        assertFalse(viewModel.state.value.isEmpty)

        repository.cards.value = emptyList()
        repository.accounts.value = emptyList()

        assertTrue(viewModel.state.value.isEmpty)
        assertFalse(OverviewUiState().isEmpty, "still loading")
    }

    @Test
    fun anAccountCanBeOpenedInEveryCurrencyOnce() {
        val viewModel = viewModel()
        repository.accounts.value = emptyList()
        assertTrue(viewModel.state.value.canOpenAccount)

        viewModel.onIntent(OverviewIntent.OpenAccountClicked)
        assertEquals(BankingRoute.OpenAccount, navigator.current)
        navigator.back()

        repository.accounts.value = listOf(EVERYDAY, TRAVEL, DOLLARS)
        assertFalse(viewModel.state.value.canOpenAccount)
        viewModel.onIntent(OverviewIntent.OpenAccountClicked)
        assertEquals(BankingRoute.Overview, navigator.current)
    }

    @Test
    fun theIdentityCheckComesBeforeAnAccount() {
        repository.accounts.value = emptyList()
        identity.value = IdentityStatus.Unconfirmed
        val viewModel = viewModel()
        assertEquals(IdentityStatus.Unconfirmed, viewModel.state.value.identity)

        viewModel.onIntent(OverviewIntent.OpenAccountClicked)
        assertEquals(1 to BankingRoute.Overview, checksOpened to navigator.current)

        identity.value = IdentityStatus.Confirmed
        viewModel.onIntent(OverviewIntent.OpenAccountClicked)
        assertEquals(1 to BankingRoute.OpenAccount, checksOpened to navigator.current)
    }

    @Test
    fun accountsShowBeforeTheIdentityIsKnown() {
        val state = viewModel(status = emptyFlow()).state.value

        assertEquals(3 to null, state.accounts.size to state.identity)
    }

    @Test
    fun anUnknownAccountOpensNothing() {
        val viewModel = viewModel()

        viewModel.onIntent(OverviewIntent.AccountClicked("missing"))

        assertEquals(BankingRoute.Overview, navigator.current)
    }
}

private val DOLLARS = SAVINGS.copy(id = AccountId("dollars"), balance = Money(0, Currency.USD))
