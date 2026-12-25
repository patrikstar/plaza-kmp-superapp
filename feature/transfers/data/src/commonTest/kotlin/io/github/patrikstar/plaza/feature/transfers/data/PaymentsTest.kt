package io.github.patrikstar.plaza.feature.transfers.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.transfers.api.CompletedPayment
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentId
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentRejection
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentRequest
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentStatus
import io.github.patrikstar.plaza.feature.transfers.domain.RecipientAccount
import io.github.patrikstar.plaza.feature.transfers.domain.TransferKey
import io.github.patrikstar.plaza.feature.transfers.domain.TransferQuote
import io.github.patrikstar.plaza.feature.transfers.domain.TransferRequest
import io.github.patrikstar.plaza.feature.transfers.domain.TransfersErrorCodes
import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.github.patrikstar.plaza.shared.kernel.Iban
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class PaymentsTest {

    private val bank = TransfersFixture()
    private val repository = bank.repository

    @AfterTest
    fun close() {
        bank.database.close()
    }

    @Test
    fun aSentPaymentShowsBeforeSendReturns() = runTest {
        val id = repository.sendPayment(payment("p1", uah(500_00))).getOrThrow()

        assertEquals(PaymentId("p1"), id)
        val payment = repository.observePayment(id).first()!!
        assertEquals(PaymentStatus.Pending, payment.status)
        assertEquals("Olena Kovalenko", payment.recipientName)
        assertEquals(OLENA, payment.recipientAccount)
        assertEquals(1, bank.accounts.refreshes)
    }

    @Test
    fun aPaymentThatIsNotHereYetIsAskedFor() = runTest {
        bank.server.pay(payment("p1", uah(500_00))).getOrThrow()

        assertEquals(PaymentStatus.Pending, repository.observePayment(PaymentId("p1")).first()?.status)
        assertNull(repository.observePayment(PaymentId("missing")).first())
    }

    @Test
    fun aRejectedPaymentSaysWhy() = runTest {
        val id = repository.sendPayment(payment("p1", uah(500_00))).getOrThrow()

        bank.server.settle("p1", isRejected = true)
        bank.sync.refresh().getOrThrow()

        val payment = repository.observePayment(id).first()!!
        assertEquals(PaymentStatus.Rejected, payment.status)
        assertEquals(PaymentRejection.AccountClosed, payment.rejection)
    }

    @Test
    fun aCompletedPaymentWithAReferenceIsToldUntilAccepted() = runTest {
        repository.sendPayment(payment("p1", uah(300_00), reference = "split:g:a:b")).getOrThrow()
        repository.sendPayment(payment("p2", uah(200_00))).getOrThrow()
        repository.sendPayment(payment("p3", uah(100_00), reference = "split:x")).getOrThrow()
        bank.sync.refresh().getOrThrow()
        bank.delivery.deliver()
        assertTrue(bank.told.isEmpty(), "All are pending")

        bank.server.settle("p1")
        bank.server.settle("p2")
        bank.server.settle("p3", isRejected = true)
        bank.sync.refresh().getOrThrow()
        bank.handlerAccepts = false
        bank.delivery.deliver()
        bank.handlerAccepts = true
        bank.delivery.deliver()
        bank.delivery.deliver()

        val expected = CompletedPayment("p1", "split:g:a:b", uah(300_00))
        assertEquals(listOf(expected, expected), bank.told)
    }

    @Test
    fun aKeptRecipientCanBePaidAgain() = runTest {
        repository.sendPayment(payment("p1", uah(10_00), to = CARD, keep = true)).getOrThrow()

        val kept = repository.observeRecipients().first().single()

        assertEquals("Olena Kovalenko", kept.name)
        assertEquals(CARD, kept.account)
    }

    @Test
    fun aForgottenRecipientGoesAway() = runTest {
        repository.sendPayment(payment("p1", uah(10_00), keep = true)).getOrThrow()

        bank.server.forgetRecipients()
        bank.sync.refresh().getOrThrow()

        assertTrue(repository.observeRecipients().first().isEmpty())
    }

    @Test
    fun aPaymentMadeByAnEarlierTryShowsAfterTheConflict() = runTest {
        bank.server.pay(payment("p1", uah(10_00))).getOrThrow()
        bank.server.writeFailure = AppError(TransfersErrorCodes.IDEMPOTENCY_CONFLICT)

        repository.sendPayment(payment("p1", uah(20_00)))

        assertEquals(uah(10_00), repository.observePayment(PaymentId("p1")).first()?.amount)
        assertEquals(1, bank.accounts.refreshes)
    }

    @Test
    fun aTransferThatCouldNotBeSentDoesntAskTheAccounts() = runTest {
        val rate = ExchangeRate.parse(Currency.UAH, Currency.EUR, "0.0206")
        val transfer = TransferRequest(
            TransferKey("t1"),
            TransfersFixture.EVERYDAY,
            TransfersFixture.TRAVEL,
            TransferQuote(uah(1_000_00), rate.convert(uah(1_000_00)), rate),
        )
        bank.server.failure = offline
        assertEquals(offline, assertIs<Outcome.Failure>(repository.transfer(transfer)).error)
        assertEquals(0, bank.accounts.refreshes)

        bank.server.failure = null
        repository.transfer(transfer).getOrThrow()
        assertEquals(1, bank.accounts.refreshes)
    }

    private fun payment(
        key: String,
        amount: Money,
        from: AccountId = TransfersFixture.EVERYDAY,
        to: RecipientAccount = OLENA,
        reference: String? = null,
        purpose: String? = null,
        keep: Boolean = false,
    ) = PaymentRequest(
        key = TransferKey(key),
        from = from,
        recipientName = "Olena Kovalenko",
        recipientAccount = to,
        amount = amount,
        purpose = purpose,
        reference = reference,
        saveRecipient = keep,
    )

    private companion object {
        val OLENA = RecipientAccount.BankAccount(Iban.of("UA", "3220010000026201234509876"))
        val CARD = RecipientAccount.Card(CardNumber("4111111111111111"))
    }
}
