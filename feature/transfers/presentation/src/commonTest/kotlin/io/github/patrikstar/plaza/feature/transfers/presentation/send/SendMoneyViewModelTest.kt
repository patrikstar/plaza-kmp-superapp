package io.github.patrikstar.plaza.feature.transfers.presentation.send

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.split.api.SplitPeopleSource
import io.github.patrikstar.plaza.feature.split.api.SplitPerson
import io.github.patrikstar.plaza.feature.transfers.api.FixedAmount
import io.github.patrikstar.plaza.feature.transfers.api.TransfersRoute
import io.github.patrikstar.plaza.feature.transfers.domain.RecipientAccount
import io.github.patrikstar.plaza.feature.transfers.domain.TransfersErrorCodes
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.CODE
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.EVERYDAY
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.FakeAccounts
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.FakeTransfersRepository
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.Home
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.OLENA
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.TRAVEL
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.eur
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.uah
import io.github.patrikstar.plaza.shared.kernel.Iban
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.flowOf

class SendMoneyViewModelTest : MainDispatcherTest() {

    private val accounts = FakeAccounts()
    private val repository = FakeTransfersRepository(accounts)
    private val navigator = Navigator(Home)
    private val people = SplitPeopleSource { flowOf(listOf(SplitPerson("Anna", "KotlinConf"))) }

    private fun viewModel(route: TransfersRoute.SendMoney = TransfersRoute.SendMoney()): SendMoneyViewModel {
        navigator.navigate(route)
        return SendMoneyViewModel(route, accounts, repository, people, FakeMoneyFormatter, navigator)
    }

    private fun SendMoneyViewModel.typeNewRecipient(amount: String = "1200") {
        onIntent(SendMoneyIntent.NewRecipientClicked)
        onIntent(SendMoneyIntent.NameChanged("  Iryna   Shevchenko "))
        onIntent(SendMoneyIntent.AccountChanged("ua21 3223 1300 0002 6007 2335 6600 1"))
        onIntent(SendMoneyIntent.AmountChanged(amount))
    }

    @Test
    fun showsAccountsKeptRecipientsAndPeopleFromSplitWithoutErrors() {
        val state = viewModel().state.value

        assertFalse(state.isLoading)
        assertEquals(listOf("everyday", "travel", "savings"), state.accounts.map { it.id })
        assertEquals(EVERYDAY.id.value, state.fromId)
        assertEquals(
            listOf(RecipientOption("olena", "Olena Kovalenko", "UA21 … 6001", isCard = false)),
            state.recipients,
        )
        assertEquals(listOf(PersonOption("Anna", "KotlinConf")), state.people)
        assertTrue(state.isNewRecipient)
        assertNull(state.accountError)
        assertFalse(state.nameError)
    }

    @Test
    fun continueWithAnEmptyFormShowsEveryErrorAndStays() {
        val viewModel = viewModel()

        viewModel.onIntent(SendMoneyIntent.ContinueClicked)

        val state = viewModel.state.value
        assertEquals(SendStep.Form, state.step)
        assertTrue(state.nameError)
        assertEquals(AccountInputError.Required, state.accountError)
        assertEquals(AmountInputError.Required, state.amountError)
    }

    @Test
    fun aMistypedIbanOrCardIsInvalid() {
        val viewModel = viewModel()

        viewModel.onIntent(SendMoneyIntent.AccountChanged("UA21 3223 1300 0002 6007 2335 6600 2"))
        assertEquals(AccountInputError.Invalid, viewModel.state.value.accountError)

        viewModel.onIntent(SendMoneyIntent.AccountChanged("4111 1111 1111 1111"))
        assertNull(viewModel.state.value.accountError)
    }

    @Test
    fun aGermanIbanCanReceiveEurosButNotHryvnias() {
        val viewModel = viewModel()
        viewModel.typeNewRecipient()

        viewModel.onIntent(SendMoneyIntent.AccountChanged("DE89 3704 0044 0532 0130 00"))
        assertEquals("UAH", viewModel.state.value.currencyCode)
        assertEquals(AccountInputError.WrongCurrency, viewModel.state.value.accountError)

        viewModel.onIntent(SendMoneyIntent.FromSelected(TRAVEL.id.value))
        assertEquals("EUR", viewModel.state.value.currencyCode)
        assertNull(viewModel.state.value.accountError)
    }

    @Test
    fun moreThanTheBalanceIsRefusedInTheForm() {
        val viewModel = viewModel()
        viewModel.typeNewRecipient(amount = "10000.01")

        viewModel.onIntent(SendMoneyIntent.ContinueClicked)

        assertEquals(SendError.InsufficientFunds, viewModel.state.value.formError)
        assertEquals(SendStep.Form, viewModel.state.value.step)
    }

    @Test
    fun aSmallPaymentIsReviewedThenSentAndOpensItsDetails() {
        val viewModel = viewModel()
        viewModel.typeNewRecipient()

        viewModel.onIntent(SendMoneyIntent.ContinueClicked)
        val review = viewModel.state.value.review
        viewModel.onIntent(SendMoneyIntent.SendClicked)

        assertEquals(
            PaymentReview("Iryna Shevchenko", "UA21 … 6001", "Everyday", "UAH 120000", null, needsCode = false),
            review,
        )
        val request = repository.payRequests.single()
        assertEquals("Iryna Shevchenko", request.recipientName)
        assertEquals(
            RecipientAccount.BankAccount(Iban.parse("UA213223130000026007233566001")!!),
            request.recipientAccount,
        )
        assertEquals(uah(1_200_00), request.amount)
        assertTrue(request.saveRecipient)
        assertNull(request.code)
        assertTrue(repository.codeRequests.isEmpty())
        assertEquals(TransfersRoute.PaymentDetails("p1"), navigator.current)
        assertEquals(listOf(Home, TransfersRoute.PaymentDetails("p1")), navigator.backStack.value)
    }

    @Test
    fun aKeptRecipientNeedsOnlyTheAmount() {
        val viewModel = viewModel()
        viewModel.onIntent(SendMoneyIntent.RecipientSelected(OLENA.id.value))
        viewModel.onIntent(SendMoneyIntent.AmountChanged("50"))

        viewModel.onIntent(SendMoneyIntent.ContinueClicked)
        viewModel.onIntent(SendMoneyIntent.SendClicked)

        val request = repository.payRequests.single()
        assertEquals(OLENA.name, request.recipientName)
        assertEquals(OLENA.account, request.recipientAccount)
    }

    @Test
    fun aLargePaymentAsksForTheCodeAndSendsOnceItIsComplete() {
        val viewModel = viewModel()
        viewModel.typeNewRecipient(amount = "10000")
        viewModel.onIntent(SendMoneyIntent.ContinueClicked)
        assertTrue(viewModel.state.value.review!!.needsCode)

        viewModel.onIntent(SendMoneyIntent.SendClicked)
        assertEquals(SendStep.Code, viewModel.state.value.step)
        assertEquals(CODE.length, viewModel.state.value.codeLength)
        viewModel.onIntent(SendMoneyIntent.CodeChanged("123"))
        assertTrue(repository.payRequests.isEmpty())
        viewModel.onIntent(SendMoneyIntent.CodeChanged(CODE))

        val request = repository.payRequests.single()
        assertEquals(CODE, request.code)
        assertEquals(repository.codeRequests.single(), request.copy(code = null))
        assertEquals(TransfersRoute.PaymentDetails("p1"), navigator.current)
    }

    @Test
    fun aWrongCodeClearsTheBoxesAndTheRetryKeepsTheKey() {
        val viewModel = viewModel()
        viewModel.typeNewRecipient(amount = "10000")
        viewModel.onIntent(SendMoneyIntent.ContinueClicked)
        viewModel.onIntent(SendMoneyIntent.SendClicked)
        repository.sendOutcomes += Outcome.Failure(AppError(TransfersErrorCodes.CODE_INVALID))

        viewModel.onIntent(SendMoneyIntent.CodeChanged("000000"))
        assertEquals(PaymentCodeError.Invalid, viewModel.state.value.codeError)
        assertEquals("", viewModel.state.value.code)
        viewModel.onIntent(SendMoneyIntent.CodeChanged(CODE))

        assertEquals(2, repository.payRequests.size)
        assertEquals(1, repository.payRequests.map { it.key }.distinct().size)
        assertEquals(TransfersRoute.PaymentDetails("p2"), navigator.current)
    }

    @Test
    fun anExpiredCodeNeedsANewOne() {
        val viewModel = viewModel()
        viewModel.typeNewRecipient(amount = "10000")
        viewModel.onIntent(SendMoneyIntent.ContinueClicked)
        viewModel.onIntent(SendMoneyIntent.SendClicked)
        repository.sendOutcomes += Outcome.Failure(AppError(TransfersErrorCodes.CODE_EXPIRED))

        viewModel.onIntent(SendMoneyIntent.CodeChanged(CODE))
        assertEquals(PaymentCodeError.Expired, viewModel.state.value.codeError)
        viewModel.onIntent(SendMoneyIntent.NewCodeClicked)

        assertEquals(2, repository.codeRequests.size)
        assertNull(viewModel.state.value.codeError)
    }

    @Test
    fun aBalanceThatDroppedMeanwhileReturnsToTheForm() {
        val viewModel = viewModel()
        viewModel.typeNewRecipient()
        viewModel.onIntent(SendMoneyIntent.ContinueClicked)
        repository.sendOutcomes += Outcome.Failure(AppError(TransfersErrorCodes.INSUFFICIENT_FUNDS))

        viewModel.onIntent(SendMoneyIntent.SendClicked)

        assertEquals(SendStep.Form, viewModel.state.value.step)
        assertEquals(SendError.InsufficientFunds, viewModel.state.value.formError)
    }

    @Test
    fun whatTheBankSaysAboutTheRecipientIsShownInTheForm() {
        val viewModel = viewModel()
        viewModel.typeNewRecipient()

        mapOf(
            TransfersErrorCodes.RECIPIENT_NOT_FOUND to SendError.RecipientNotFound,
            TransfersErrorCodes.RECIPIENT_CURRENCY to SendError.RecipientCurrency,
            TransfersErrorCodes.SAME_ACCOUNT to SendError.SameAccount,
        ).forEach { (code, expected) ->
            viewModel.onIntent(SendMoneyIntent.ContinueClicked)
            repository.sendOutcomes += Outcome.Failure(AppError(code))
            viewModel.onIntent(SendMoneyIntent.SendClicked)

            assertEquals(SendStep.Form, viewModel.state.value.step)
            assertEquals(expected, viewModel.state.value.formError)
        }
    }

    @Test
    fun aRecipientNobodyHasIsSaidBeforeACodeIsSent() {
        val viewModel = viewModel()
        viewModel.typeNewRecipient(amount = "10000")
        viewModel.onIntent(SendMoneyIntent.ContinueClicked)
        repository.codeOutcome = Outcome.Failure(AppError(TransfersErrorCodes.RECIPIENT_NOT_FOUND))

        viewModel.onIntent(SendMoneyIntent.SendClicked)

        assertEquals(SendStep.Form, viewModel.state.value.step)
        assertEquals(SendError.RecipientNotFound, viewModel.state.value.formError)
    }

    @Test
    fun aCodeTheAppDidNotExpectIsAskedFor() {
        val viewModel = viewModel()
        viewModel.typeNewRecipient()
        viewModel.onIntent(SendMoneyIntent.ContinueClicked)
        repository.sendOutcomes += Outcome.Failure(AppError(TransfersErrorCodes.CODE_REQUIRED))

        viewModel.onIntent(SendMoneyIntent.SendClicked)
        assertEquals(SendStep.Code, viewModel.state.value.step)
        viewModel.onIntent(SendMoneyIntent.CodeChanged(CODE))

        assertEquals(CODE, repository.payRequests.last().code)
        assertEquals(TransfersRoute.PaymentDetails("p2"), navigator.current)
    }

    @Test
    fun aChangedPaymentAfterALostAnswerOpensTheOneThatWasSent() {
        val viewModel = viewModel()
        viewModel.typeNewRecipient(amount = "100")
        viewModel.onIntent(SendMoneyIntent.ContinueClicked)
        repository.sendOutcomes += Outcome.Failure(AppError(ClientErrorCodes.TIMEOUT))
        viewModel.onIntent(SendMoneyIntent.SendClicked)
        viewModel.onDialogDismissed(ScreenDialog.GeneralError)

        viewModel.onIntent(SendMoneyIntent.BackClicked)
        viewModel.onIntent(SendMoneyIntent.AmountChanged("200"))
        viewModel.onIntent(SendMoneyIntent.ContinueClicked)
        repository.sendOutcomes += Outcome.Failure(AppError(TransfersErrorCodes.IDEMPOTENCY_CONFLICT))
        viewModel.onIntent(SendMoneyIntent.SendClicked)

        // One key for both, or the bank would send the money twice.
        val sentKey = repository.payRequests.map { it.key }.distinct().single()
        assertNull(viewModel.overlays.value.dialog)
        assertEquals(
            listOf(Home, TransfersRoute.PaymentDetails(sentKey.value)),
            navigator.backStack.value,
        )
    }

    @Test
    fun aCodeForAPaymentThatWasAlreadySentOpensIt() {
        val viewModel = viewModel()
        viewModel.typeNewRecipient(amount = "10000")
        viewModel.onIntent(SendMoneyIntent.ContinueClicked)
        repository.codeOutcome = Outcome.Failure(AppError(TransfersErrorCodes.IDEMPOTENCY_CONFLICT))

        viewModel.onIntent(SendMoneyIntent.SendClicked)

        val key = repository.codeRequests.single().key
        assertNull(viewModel.overlays.value.dialog)
        assertEquals(TransfersRoute.PaymentDetails(key.value), navigator.current)
    }

    @Test
    fun backWalksTheStepsThenLeaves() {
        val viewModel = viewModel()
        viewModel.typeNewRecipient(amount = "10000")
        viewModel.onIntent(SendMoneyIntent.ContinueClicked)
        viewModel.onIntent(SendMoneyIntent.SendClicked)

        viewModel.onIntent(SendMoneyIntent.BackClicked)
        assertEquals(SendStep.Review, viewModel.state.value.step)
        viewModel.onIntent(SendMoneyIntent.BackClicked)
        assertEquals(SendStep.Form, viewModel.state.value.step)
        viewModel.onIntent(SendMoneyIntent.BackClicked)

        assertEquals(Home, navigator.current)
        assertTrue(repository.payRequests.isEmpty())
    }

    @Test
    fun aDebtFromSplitKeepsItsAmountAndCurrencyAndPassesTheReference() {
        val route = TransfersRoute.SendMoney(
            recipientName = "olena kovalenko",
            amount = FixedAmount(minor = 30_50, currencyCode = "EUR", fractionDigits = 2),
            purpose = "Split · KotlinConf",
            reference = "split:berlin:me:olena",
        )
        val viewModel = viewModel(route)

        val state = viewModel.state.value
        assertTrue(state.isAmountFixed)
        assertEquals("EUR 3050", state.fixedAmount)
        assertEquals(listOf(TRAVEL.id.value), state.accounts.map { it.id })
        assertEquals(OLENA.id.value, state.selectedRecipientId)
        viewModel.onIntent(SendMoneyIntent.AmountChanged("1"))
        assertEquals("30.50", viewModel.state.value.amount)

        // The debt goes to another account of hers.
        viewModel.onIntent(SendMoneyIntent.NewRecipientClicked)
        viewModel.onIntent(SendMoneyIntent.NameChanged("Olena Kovalenko"))
        viewModel.onIntent(SendMoneyIntent.AccountChanged("DE89 3704 0044 0532 0130 00"))
        viewModel.onIntent(SendMoneyIntent.ContinueClicked)
        viewModel.onIntent(SendMoneyIntent.SendClicked)

        val request = repository.payRequests.single()
        assertEquals(eur(30_50), request.amount)
        assertEquals("split:berlin:me:olena", request.reference)
        assertEquals("Split · KotlinConf", request.purpose)
    }

    @Test
    fun aDebtInACurrencyIHoldNoAccountInCantBeSent() {
        val viewModel = viewModel(
            TransfersRoute.SendMoney(recipientName = "Anna", amount = FixedAmount(10_00, "USD", 2)),
        )

        viewModel.onIntent(SendMoneyIntent.ContinueClicked)

        assertEquals(SendError.NoAccountInCurrency, viewModel.state.value.formError)
        assertEquals("USD", viewModel.state.value.currencyCode)
        assertEquals(SendStep.Form, viewModel.state.value.step)
    }
}
