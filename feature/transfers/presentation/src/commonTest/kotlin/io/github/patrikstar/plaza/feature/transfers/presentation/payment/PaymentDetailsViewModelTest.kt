package io.github.patrikstar.plaza.feature.transfers.presentation.payment

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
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
import io.github.patrikstar.plaza.feature.transfers.presentation.testing.uah
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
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

    private fun viewModel() = PaymentDetailsViewModel("p1", repository, accounts, FakeMoneyFormatter, navigator)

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
