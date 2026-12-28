package io.github.patrikstar.plaza.feature.transfers.presentation.payment

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.split.api.BankPayment
import io.github.patrikstar.plaza.feature.split.api.BankPaymentInSplit
import io.github.patrikstar.plaza.feature.split.api.OpenSplit
import io.github.patrikstar.plaza.feature.transfers.api.TransfersRoute
import io.github.patrikstar.plaza.feature.transfers.domain.Payment
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentId
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentRejection
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentStatus
import io.github.patrikstar.plaza.feature.transfers.domain.RecipientAccount
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.EVERYDAY
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.FakeAccounts
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.FakeTransfersRepository
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.Home
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.OLENA
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.LocalDateTime

class PaymentDetailsViewModelTest : MainDispatcherTest() {

    private val accounts = FakeAccounts()
    private val repository = FakeTransfersRepository(accounts)
    private val navigator = Navigator(Home).apply {
        navigate(TransfersRoute.PaymentDetails("p1"))
    }
    private val sentAt = LocalDateTime(2026, 12, 20, 14, 5)
    private val pending = Payment(
        id = PaymentId("p1"),
        accountId = EVERYDAY.id,
        recipientName = OLENA.name,
        recipientAccount = OLENA.account,
        amount = uah(1_200_00),
        status = PaymentStatus.Pending,
        rejection = null,
        purpose = null,
        sentAt = sentAt,
        settledAt = null,
    )

    private val completed = pending.copy(status = PaymentStatus.Completed, settledAt = sentAt)
    private val inSplit = MutableStateFlow<Map<String, BankPaymentInSplit>>(emptyMap())
    private val shared = mutableListOf<BankPayment>()
    private val openedGroups = mutableListOf<String>()
    private val openSplit = object : OpenSplit {
        override fun share(payment: BankPayment) {
            shared += payment
        }

        override fun group(groupId: String) {
            openedGroups += groupId
        }
    }

    private fun viewModel() =
        PaymentDetailsViewModel("p1", repository, accounts, { inSplit }, FakeMoneyFormatter, navigator, openSplit)

    @Test
    fun onlyACompletedPaymentCanBeSplit() {
        repository.payments.value = listOf(pending)
        val viewModel = viewModel()
        assertFalse(viewModel.state.value.canSplit)
        viewModel.onIntent(PaymentDetailsIntent.SplitClicked)
        assertEquals(emptyList(), shared)

        repository.payments.value = listOf(completed)
        assertTrue(viewModel.state.value.canSplit)
        viewModel.onIntent(PaymentDetailsIntent.SplitClicked)

        assertEquals(listOf(BankPayment("p1", OLENA.name, uah(1_200_00))), shared)
    }

    @Test
    fun thePurposeNamesTheExpense() {
        repository.payments.value = listOf(completed.copy(purpose = "Dinner"))

        viewModel().onIntent(PaymentDetailsIntent.SplitClicked)

        assertEquals("Dinner", shared.single().title)
    }

    @Test
    fun aPaymentInSplitOpensItsGroup() {
        repository.payments.value = listOf(completed)
        inSplit.value = mapOf("p1" to BankPaymentInSplit.Expense("lviv", "Weekend in Lviv", "e1"))
        val viewModel = viewModel()
        assertEquals("Weekend in Lviv", viewModel.state.value.splitGroupName)
        assertFalse(viewModel.state.value.canSplit)

        viewModel.onIntent(PaymentDetailsIntent.SplitClicked)

        assertEquals(listOf("lviv"), openedGroups)
    }

    @Test
    fun aDebtPaidToSplitIsNotSplitAgain() {
        repository.payments.value = listOf(completed)
        inSplit.value = mapOf("p1" to BankPaymentInSplit.SettledDebt)

        val state = viewModel().state.value

        assertFalse(state.canSplit)
        assertNull(state.splitGroupName)
    }

    @Test
    fun showsThePendingPayment() {
        repository.payments.value = listOf(pending)

        val state = viewModel().state.value

        assertEquals(PaymentStatusUi.Pending, state.status)
        assertEquals("UAH 120000", state.amount)
        assertEquals("Olena Kovalenko", state.recipientName)
        assertEquals("UA21 … 6001", state.recipientAccount)
        assertEquals("Everyday", state.fromAccountName)
        assertEquals(LocalTimeUi(2026, 12, 20, 14, 5), state.sentAt)
        assertNull(state.settledAt)
    }

    @Test
    fun followsTheStatusWhileOpen() {
        repository.payments.value = listOf(pending)
        val viewModel = viewModel()
        val settledAt = LocalDateTime(2026, 12, 20, 14, 6)

        repository.payments.value = listOf(
            pending.copy(
                status = PaymentStatus.Rejected,
                rejection = PaymentRejection.AccountClosed,
                settledAt = settledAt,
            ),
        )

        assertEquals(PaymentStatusUi.RejectedAccountClosed, viewModel.state.value.status)
        assertEquals(LocalTimeUi(2026, 12, 20, 14, 6), viewModel.state.value.settledAt)
    }

    @Test
    fun anUnknownPaymentShowsNotFound() {
        assertEquals(ScreenDialog.NotFound, viewModel().overlays.value.dialog)
    }

    @Test
    fun doneGoesBack() {
        repository.payments.value = listOf(pending)

        viewModel().onIntent(PaymentDetailsIntent.DoneClicked)

        assertEquals(Home, navigator.current)
    }

    @Test
    fun moneyBetweenPeopleWaitsUntilThePurchaseIsOver() {
        val held = pending.copy(recipientAccount = RecipientAccount.Person("marta"))
        repository.payments.value = listOf(held)
        val viewModel = viewModel()
        assertEquals(PaymentStatusUi.Held, viewModel.state.value.status)

        repository.payments.value = listOf(
            held.copy(status = PaymentStatus.Rejected, rejection = PaymentRejection.Returned, settledAt = sentAt),
        )
        assertEquals(PaymentStatusUi.Returned, viewModel.state.value.status)
    }
}
