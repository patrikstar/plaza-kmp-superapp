package io.github.patrikstar.plaza.feature.banking.presentation.payment

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.banking.domain.Payment
import io.github.patrikstar.plaza.feature.banking.domain.PaymentId
import io.github.patrikstar.plaza.feature.banking.domain.PaymentRejection
import io.github.patrikstar.plaza.feature.banking.domain.PaymentStatus
import io.github.patrikstar.plaza.feature.banking.presentation.MainDispatcherTest
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.testing.EVERYDAY
import io.github.patrikstar.plaza.feature.banking.presentation.testing.FakeBankingRepository
import io.github.patrikstar.plaza.feature.banking.presentation.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.feature.banking.presentation.testing.Home
import io.github.patrikstar.plaza.feature.banking.presentation.testing.OLENA
import io.github.patrikstar.plaza.feature.banking.presentation.testing.uah
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDateTime

class PaymentDetailsViewModelTest : MainDispatcherTest() {

    private val repository = FakeBankingRepository()
    private val navigator = Navigator(Home).apply {
        navigate(BankingRoute.Overview)
        navigate(BankingRoute.PaymentDetails("p1"))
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

    private fun viewModel() = PaymentDetailsViewModel("p1", repository, FakeMoneyFormatter, navigator)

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

        assertEquals(BankingRoute.Overview, navigator.current)
    }
}
