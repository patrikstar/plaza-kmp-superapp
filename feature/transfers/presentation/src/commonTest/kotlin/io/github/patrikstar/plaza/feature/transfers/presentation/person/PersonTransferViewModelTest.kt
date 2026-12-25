package io.github.patrikstar.plaza.feature.transfers.presentation.person

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.transfers.api.FixedAmount
import io.github.patrikstar.plaza.feature.transfers.api.TransferId
import io.github.patrikstar.plaza.feature.transfers.api.TransferKind
import io.github.patrikstar.plaza.feature.transfers.api.TransferStatus
import io.github.patrikstar.plaza.feature.transfers.api.TransferSummary
import io.github.patrikstar.plaza.feature.transfers.api.TransfersRoute
import io.github.patrikstar.plaza.feature.transfers.domain.RecipientAccount
import io.github.patrikstar.plaza.feature.transfers.domain.TransfersErrorCodes
import io.github.patrikstar.plaza.feature.transfers.presentation.send.PaymentCodeError
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.CODE
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.EVERYDAY
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.FakeAccounts
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.FakeTransfersRepository
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.Home
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.TRAVEL
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.eur
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.uah
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Money to, from, and asked by another user of Plaza. */
class PersonTransferViewModelTest : MainDispatcherTest() {

    private val accounts = FakeAccounts()
    private val repository = FakeTransfersRepository(accounts)
    private val navigator = Navigator(Home).apply {
        navigate(TransfersRoute.WithPerson("marta", "Marta"))
    }

    private fun viewModel(requestId: String? = null) = PersonTransferViewModel(
        PersonTransfer("marta", "Marta", requestId),
        accounts,
        repository,
        FakeMoneyFormatter,
        navigator,
    )

    private fun buying(amount: Money = uah(350_00)): PersonTransferViewModel {
        val purchase = TransfersRoute.PayHeld(
            paymentId = "order",
            personId = "marta",
            personName = "Marta",
            amount = with(amount) { FixedAmount(amountMinor, currency.code, currency.fractionDigits) },
            title = "City bike",
            heldFor = "bike",
        )
        val target = PersonTransfer("marta", "Marta", held = purchase)
        return PersonTransferViewModel(target, accounts, repository, FakeMoneyFormatter, navigator)
    }

    private fun viewModelWith(amount: String) =
        viewModel().apply { onIntent(PersonTransferIntent.AmountChanged(amount)) }

    private fun askedForMoney(amount: Money = uah(350_00), status: TransferStatus = TransferStatus.Open) {
        repository.cards.value = mapOf(
            TransferId("ask") to TransferSummary(TransferKind.Request, amount, isPayerMe = true, status = status),
        )
    }

    @Test
    fun sendsFromTheChosenAccountWithoutAnyNumber() {
        val viewModel = viewModelWith("12.5")
        viewModel.onIntent(PersonTransferIntent.AccountSelected(TRAVEL.id.value))

        viewModel.onIntent(PersonTransferIntent.SendClicked)

        val payment = repository.payRequests.single()
        assertEquals(TRAVEL.id, payment.from)
        assertEquals(RecipientAccount.Person("marta"), payment.recipientAccount)
        assertEquals("Marta", payment.recipientName)
        assertEquals(eur(12_50), payment.amount)
        assertNull(payment.requestId)
        assertFalse(payment.saveRecipient)
        assertEquals(Home, navigator.current)
    }

    @Test
    fun asksForMoneyAlsoMoreThanIHave() {
        val viewModel = viewModelWith("99000")
        assertEquals(PersonTransferError.InsufficientFunds, viewModel.state.value.error)
        assertFalse(viewModel.state.value.canSend)

        viewModel.onIntent(PersonTransferIntent.RequestClicked)

        assertEquals("marta", repository.moneyRequests.single().payerId)
        assertEquals(uah(99_000_00), repository.moneyRequests.single().amount)
        assertTrue(repository.payRequests.isEmpty())
        assertEquals(Home, navigator.current)
    }

    @Test
    fun aWrongAmountIsSaidAndNothingIsSent() {
        val viewModel = viewModel()
        assertNull(viewModel.state.value.amountError)

        viewModel.onIntent(PersonTransferIntent.SendClicked)

        assertEquals(AmountInputError.Required, viewModel.state.value.amountError)
        assertTrue(repository.payRequests.isEmpty())
        assertFalse(viewModel.state.value.isSending)
    }

    @Test
    fun startsWithAnAccountTheOtherCanReceiveOn() {
        repository.personCurrencies = setOf("EUR")

        val viewModel = viewModel()

        assertEquals(TRAVEL.id.value, viewModel.state.value.accountId)
        assertEquals("EUR", viewModel.state.value.currencyCode)
    }

    @Test
    fun saysBeforeSendingThatTheOtherHasNoSuchAccount() {
        repository.personCurrencies = setOf("EUR")
        val viewModel = viewModelWith("50")

        viewModel.onIntent(PersonTransferIntent.AccountSelected(EVERYDAY.id.value))
        viewModel.onIntent(PersonTransferIntent.SendClicked)
        viewModel.onIntent(PersonTransferIntent.RequestClicked)

        assertEquals(PersonTransferError.PersonCurrency, viewModel.state.value.error)
        assertTrue(repository.payRequests.isEmpty() && repository.moneyRequests.isEmpty())
    }

    @Test
    fun offlineNothingIsSentAndTheSheetStays() {
        val noConnection = Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))
        repository.personOutcomes += listOf(noConnection, noConnection)
        val viewModel = viewModelWith("50")
        assertTrue(viewModel.state.value.isOffline)

        viewModel.onIntent(PersonTransferIntent.SendClicked)
        assertTrue(viewModel.state.value.isOffline)
        assertTrue(repository.payRequests.isEmpty())
        assertNotEquals(Home, navigator.current)

        // The connection is back.
        viewModel.onIntent(PersonTransferIntent.SendClicked)
        assertFalse(viewModel.state.value.isOffline)
        assertEquals(uah(50_00), repository.payRequests.single().amount)
        assertEquals(Home, navigator.current)
    }

    @Test
    fun aServerThatDoesntAnswerIsAProblemOnlyOnceMoneyIsSent() {
        val unavailable = Outcome.Failure(AppError(CommonErrorCodes.SERVER_UNAVAILABLE))
        repository.personOutcomes += listOf(unavailable, unavailable)
        val viewModel = viewModelWith("50")
        assertNull(viewModel.overlays.value.dialog)

        viewModel.onIntent(PersonTransferIntent.SendClicked)

        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)
        assertTrue(repository.payRequests.isEmpty())
        assertNotEquals(Home, navigator.current)
    }

    @Test
    fun aRetryAfterALostAnswerKeepsTheKeyAndAConflictMeansItIsDone() {
        repository.sendOutcomes += Outcome.Failure(AppError(ClientErrorCodes.TIMEOUT))
        repository.sendOutcomes += Outcome.Failure(AppError(TransfersErrorCodes.IDEMPOTENCY_CONFLICT))
        val viewModel = viewModelWith("50")

        viewModel.onIntent(PersonTransferIntent.SendClicked)
        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)
        viewModel.onIntent(PersonTransferIntent.AmountChanged("60"))
        viewModel.onIntent(PersonTransferIntent.SendClicked)

        assertEquals(1, repository.payRequests.map { it.key }.distinct().size)
        assertEquals(Home, navigator.current)
    }

    @Test
    fun aLargeAmountNeedsTheCode() {
        val viewModel = viewModelWith("10000")

        viewModel.onIntent(PersonTransferIntent.SendClicked)
        assertTrue(viewModel.state.value.isCodeStep)
        assertTrue(repository.payRequests.isEmpty())

        repository.sendOutcomes += Outcome.Failure(AppError(TransfersErrorCodes.CODE_INVALID))
        viewModel.onIntent(PersonTransferIntent.CodeChanged("000000"))
        assertEquals(PaymentCodeError.Invalid, viewModel.state.value.codeError)
        assertEquals("", viewModel.state.value.code)

        viewModel.onIntent(PersonTransferIntent.CodeChanged(CODE))
        assertEquals(CODE, repository.payRequests.last().code)
        assertEquals(Home, navigator.current)
    }

    @Test
    fun paysExactlyWhatWasAskedFor() {
        askedForMoney(eur(20_00))
        val viewModel = viewModel(requestId = "ask")
        assertEquals("EUR 2000", viewModel.state.value.askedAmount)
        assertEquals(listOf(TRAVEL.id.value), viewModel.state.value.accounts.map { it.id })
        assertFalse(viewModel.state.value.canRequest)

        viewModel.onIntent(PersonTransferIntent.AmountChanged("1"))
        viewModel.onIntent(PersonTransferIntent.SendClicked)

        val payment = repository.payRequests.single()
        assertEquals("ask", payment.requestId)
        assertEquals(eur(20_00), payment.amount)
        assertEquals(Home, navigator.current)
    }

    @Test
    fun aRequestTakenBackMeanwhileCanNoLongerBePaid() {
        askedForMoney()
        val viewModel = viewModel(requestId = "ask")
        assertTrue(viewModel.state.value.canSend)

        askedForMoney(status = TransferStatus.Cancelled)

        assertEquals(PersonTransferError.RequestClosed, viewModel.state.value.error)
        assertFalse(viewModel.state.value.canSend)
    }

    @Test
    fun theServerKnowsFirstThatARequestIsClosed() {
        askedForMoney()
        repository.sendOutcomes += Outcome.Failure(AppError(TransfersErrorCodes.REQUEST_CLOSED))
        val viewModel = viewModel(requestId = "ask")

        viewModel.onIntent(PersonTransferIntent.SendClicked)

        assertEquals(PersonTransferError.RequestClosed, viewModel.state.value.error)
        assertNotEquals(Home, navigator.current)
    }

    @Test
    fun withoutAnAccountInTheCurrencyARequestCantBePaid() {
        accounts.accounts.value = listOf(TRAVEL)
        askedForMoney(uah(350_00))

        val state = viewModel(requestId = "ask").state.value

        assertEquals(PersonTransferError.NoAccountInCurrency, state.error)
        assertEquals("UAH", state.currencyCode)
        assertFalse(state.canSend)
    }

    @Test
    fun aRequestThatIsNotHereIsNotFound() {
        assertEquals(ScreenDialog.NotFound, viewModel(requestId = "gone").overlays.value.dialog)
    }

    @Test
    fun paysExactlyThePriceOfWhatIsBought() {
        val viewModel = buying(eur(20_00))
        assertEquals("EUR 2000" to "City bike", viewModel.state.value.askedAmount to viewModel.state.value.purchase)
        assertEquals(listOf(TRAVEL.id.value), viewModel.state.value.accounts.map { it.id })
        assertFalse(viewModel.state.value.canRequest)

        viewModel.onIntent(PersonTransferIntent.AmountChanged("1"))
        viewModel.onIntent(PersonTransferIntent.SendClicked)

        val payment = repository.payRequests.single()
        assertEquals("order" to "bike", payment.key.value to payment.heldFor)
        assertEquals(eur(20_00) to "City bike", payment.amount to payment.purpose)
        assertEquals(Home, navigator.current)
    }

    @Test
    fun saysWhenSomebodyWasFasterToBuy() {
        repository.sendOutcomes += Outcome.Failure(AppError(TransfersErrorCodes.HOLD_REFUSED))
        val viewModel = buying()

        viewModel.onIntent(PersonTransferIntent.SendClicked)

        assertEquals(PersonTransferError.NotForSale, viewModel.state.value.error)
        assertNotEquals(Home, navigator.current)
    }
}
