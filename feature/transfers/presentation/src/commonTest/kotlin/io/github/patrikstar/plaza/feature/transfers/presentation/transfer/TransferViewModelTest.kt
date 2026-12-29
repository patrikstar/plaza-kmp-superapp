package io.github.patrikstar.plaza.feature.transfers.presentation.transfer

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.core.testing.eur
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountKind
import io.github.patrikstar.plaza.feature.accounts.api.AccountsRoute
import io.github.patrikstar.plaza.feature.accounts.api.BankAccount
import io.github.patrikstar.plaza.feature.accounts.api.SavingsAccount
import io.github.patrikstar.plaza.feature.transfers.api.TransfersRoute
import io.github.patrikstar.plaza.feature.transfers.domain.TransferBetweenAccounts
import io.github.patrikstar.plaza.feature.transfers.domain.TransfersErrorCodes
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.EVERYDAY
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.FakeAccounts
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.FakeTransfersRepository
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.Home
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.SAVINGS
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.TRAVEL
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class TransferViewModelTest : MainDispatcherTest() {

    private val accounts = FakeAccounts()
    private val repository = FakeTransfersRepository(accounts)
    private val route = TransfersRoute.BetweenAccounts(fromAccountId = EVERYDAY.id.value)
    private val navigator = Navigator(Home).apply {
        navigate(route)
    }

    private fun viewModel(route: TransfersRoute.BetweenAccounts = this.route) = TransferViewModel(
        route = route,
        myAccounts = accounts,
        transfer = TransferBetweenAccounts(repository),
        moneyFormatter = FakeMoneyFormatter,
        navigator = navigator,
    )

    @Test
    fun startsFromTheRoutesAccountToTheNextOne() {
        val state = viewModel().state.value

        assertEquals(EVERYDAY.id.value, state.fromId)
        assertEquals(TRAVEL.id.value, state.toId)
        assertEquals(listOf("travel", "savings"), state.targets.map { it.id })
        assertEquals("UAH", state.currencyCode)
        assertFalse(state.canSend)
        assertNull(state.amountError)
    }

    @Test
    fun withoutARouteAccountStartsFromTheFirst() {
        assertEquals(EVERYDAY.id.value, viewModel(TransfersRoute.BetweenAccounts()).state.value.fromId)
    }

    @Test
    fun savingsAndTheirCurrentAccountAreForEachOther() {
        val piggyBank = BankAccount(AccountId("piggy"), "Piggy bank", "UA21", eur(0), kind = AccountKind.Savings)
        accounts.savings.value = listOf(SavingsAccount(piggyBank, 200, eur(0), LocalDate(2027, 1, 1)))
        val viewModel = viewModel(TransfersRoute.BetweenAccounts(TRAVEL.id.value))

        assertEquals("piggy", viewModel.state.value.toId)

        viewModel.onIntent(TransferIntent.FromSelected("piggy"))
        assertEquals("piggy" to TRAVEL.id.value, viewModel.state.value.fromId to viewModel.state.value.toId)
    }

    @Test
    fun oneCurrencyReceivesTheSameAmount() {
        val viewModel = viewModel()
        viewModel.onIntent(TransferIntent.ToSelected(SAVINGS.id.value))

        viewModel.onIntent(TransferIntent.AmountChanged("250"))

        assertEquals("UAH 25000", viewModel.state.value.receive)
        assertNull(viewModel.state.value.rate)
        assertTrue(viewModel.state.value.canSend)
    }

    @Test
    fun anotherCurrencyShowsTheRateAndWhatArrives() {
        val viewModel = viewModel()

        viewModel.onIntent(TransferIntent.AmountChanged("1000"))

        assertEquals("EUR 2060", viewModel.state.value.receive)
        assertEquals("1 UAH = 0.0206 EUR", viewModel.state.value.rate)
    }

    @Test
    fun moreThanTheBalanceCantBeSent() {
        val viewModel = viewModel()

        viewModel.onIntent(TransferIntent.AmountChanged("10000.01"))

        assertEquals(TransferError.InsufficientFunds, viewModel.state.value.error)
        assertFalse(viewModel.state.value.canSend)
    }

    @Test
    fun aRateThatCantBeLoadedIsSaid() {
        repository.rate = Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))
        val viewModel = viewModel()

        viewModel.onIntent(TransferIntent.AmountChanged("100"))

        assertEquals(TransferError.RateUnavailable, viewModel.state.value.error)
    }

    @Test
    fun anInvalidAmountShowsItsError() {
        val viewModel = viewModel()

        viewModel.onIntent(TransferIntent.AmountChanged("1.234"))

        assertEquals(AmountInputError.TooManyFractionDigits, viewModel.state.value.amountError)
        assertFalse(viewModel.state.value.canSend)
    }

    @Test
    fun theTargetCantBeTheSource() {
        val viewModel = viewModel()

        viewModel.onIntent(TransferIntent.ToSelected(EVERYDAY.id.value))
        assertEquals(TRAVEL.id.value, viewModel.state.value.toId)

        viewModel.onIntent(TransferIntent.FromSelected(TRAVEL.id.value))
        assertEquals(TRAVEL.id.value, viewModel.state.value.fromId)
        assertEquals(EVERYDAY.id.value, viewModel.state.value.toId)
        assertEquals("EUR", viewModel.state.value.currencyCode)
    }

    @Test
    fun sendsTheQuoteOnceAndCloses() {
        val viewModel = viewModel()
        viewModel.onIntent(TransferIntent.AmountChanged("1000"))

        viewModel.onIntent(TransferIntent.SendClicked)
        viewModel.onIntent(TransferIntent.SendClicked)

        val sent = repository.transfers.single()
        assertEquals(uah(1_000_00), sent.quote.debit)
        assertEquals(eur(20_60), sent.quote.credit)
        assertEquals(Home, navigator.current)
    }

    @Test
    fun aRetryUsesTheSameKey() {
        repository.transferOutcome = Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))
        val viewModel = viewModel()
        viewModel.onIntent(TransferIntent.AmountChanged("10"))

        viewModel.onIntent(TransferIntent.SendClicked)
        repository.transferOutcome = null
        viewModel.onIntent(TransferIntent.SendClicked)

        assertEquals(2, repository.transfers.size)
        assertEquals(repository.transfers[0].key, repository.transfers[1].key)
        assertEquals(Home, navigator.current)
    }

    @Test
    fun aChangedTransferAfterALostAnswerShowsTheOneThatWasMade() {
        repository.transferOutcome = Outcome.Failure(AppError(ClientErrorCodes.TIMEOUT))
        val viewModel = viewModel()
        viewModel.onIntent(TransferIntent.AmountChanged("10"))
        viewModel.onIntent(TransferIntent.SendClicked)
        viewModel.onDialogDismissed(ScreenDialog.GeneralError)

        repository.rate = Outcome.Success(ExchangeRate.parse(Currency.EUR, Currency.UAH, "48.5"))
        viewModel.onIntent(TransferIntent.FromSelected(TRAVEL.id.value))
        repository.transferOutcome = Outcome.Failure(AppError(TransfersErrorCodes.IDEMPOTENCY_CONFLICT))
        viewModel.onIntent(TransferIntent.SendClicked)

        // One key for both, or the bank would move the money twice.
        assertEquals(1, repository.transfers.map { it.key }.distinct().size)
        assertNull(viewModel.overlays.value.dialog)
        assertEquals(
            listOf(Home, AccountsRoute.AccountHistory(EVERYDAY.id.value)),
            navigator.backStack.value,
        )
    }

    @Test
    fun aNewRateIsShownAndSentOnlyWhenTheUserAgrees() {
        val viewModel = viewModel()
        viewModel.onIntent(TransferIntent.AmountChanged("1000"))
        repository.transferOutcome = Outcome.Failure(AppError(TransfersErrorCodes.RATE_CHANGED))
        repository.rate = Outcome.Success(ExchangeRate.parse(Currency.UAH, Currency.EUR, "0.0200"))

        viewModel.onIntent(TransferIntent.SendClicked)

        assertTrue(viewModel.state.value.isRateChanged)
        assertEquals("EUR 2000", viewModel.state.value.receive)
        assertEquals(1, repository.transfers.size)
        assertEquals(route, navigator.current)

        repository.transferOutcome = null
        viewModel.onIntent(TransferIntent.SendClicked)

        assertEquals(eur(20_00), repository.transfers.last().quote.credit)
        assertEquals(Home, navigator.current)
    }

    @Test
    fun aBalanceThatShrankMeanwhileIsShownInTheForm() {
        val viewModel = viewModel()
        viewModel.onIntent(TransferIntent.ToSelected(SAVINGS.id.value))
        viewModel.onIntent(TransferIntent.AmountChanged("100"))
        repository.transferOutcome = Outcome.Failure(AppError(TransfersErrorCodes.INSUFFICIENT_FUNDS))

        viewModel.onIntent(TransferIntent.SendClicked)

        assertEquals(TransferError.InsufficientFunds, viewModel.state.value.error)
        assertEquals(route, navigator.current)
    }
}
