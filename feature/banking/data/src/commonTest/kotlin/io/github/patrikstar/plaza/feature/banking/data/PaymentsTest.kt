package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.feature.banking.api.CompletedPayment
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPaymentStatus
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.PaymentId
import io.github.patrikstar.plaza.feature.banking.domain.PaymentRejection
import io.github.patrikstar.plaza.feature.banking.domain.PaymentRequest
import io.github.patrikstar.plaza.feature.banking.domain.PaymentStatus
import io.github.patrikstar.plaza.feature.banking.domain.RecipientAccount
import io.github.patrikstar.plaza.feature.banking.domain.TransactionKind
import io.github.patrikstar.plaza.feature.banking.domain.TransactionQuery
import io.github.patrikstar.plaza.feature.banking.domain.TransferKey
import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.github.patrikstar.plaza.shared.kernel.Iban
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class PaymentsTest {

    private val bank = BankingFixture()
    private val repository = bank.repository

    @BeforeTest
    fun open() {
        bank.openAccounts()
    }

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
        assertEquals(uah(49_500_00), bank.account(BankingFixture.EVERYDAY).balance)
        val line = latest()
        assertEquals(TransactionKind.PaymentOut, line.kind)
        assertEquals(PaymentStatus.Pending, line.paymentStatus)
        assertEquals(id, line.paymentId)
    }

    @Test
    fun aPaymentThatIsNotHereYetIsAskedFor() = runTest {
        repository.observeAccounts().first()
        bank.server.pay(payment("p1", uah(500_00))).getOrThrow()

        assertEquals(PaymentStatus.Pending, repository.observePayment(PaymentId("p1")).first()?.status)
        assertNull(repository.observePayment(PaymentId("missing")).first())
    }

    @Test
    fun aRejectedPaymentComesBack() = runTest {
        val id = repository.sendPayment(payment("p1", uah(500_00), purpose = "Вечеря у Львові")).getOrThrow()

        bank.server.settle("p1", isRejected = true)
        bank.sync.refresh().getOrThrow()

        val payment = repository.observePayment(id).first()!!
        assertEquals(PaymentStatus.Rejected, payment.status)
        assertEquals(PaymentRejection.AccountClosed, payment.rejection)
        assertEquals(uah(50_000_00), bank.account(BankingFixture.EVERYDAY).balance)
        val found = bank.allPages(BankingFixture.EVERYDAY, TransactionQuery(text = "львов"))
        assertEquals(listOf(TransactionKind.Refund, TransactionKind.PaymentOut), found.map { it.kind })
    }

    @Test
    fun anotherMiniAppFollowsItsPaymentsByReference() = runTest {
        assertTrue(repository.observePayments("chat:").first().isEmpty())
        repository.sendPayment(payment("p1", uah(5_00), reference = "chat:1")).getOrThrow()
        repository.sendPayment(payment("p2", uah(5_00), to = CARD, reference = "chat:2")).getOrThrow()
        repository.sendPayment(payment("p3", uah(5_00), reference = "split:chat:")).getOrThrow()
        repository.sendPayment(payment("p4", uah(5_00))).getOrThrow()

        val sent = repository.observePayments("chat:").first()
        assertEquals(setOf("chat:1", "chat:2"), sent.map { it.reference }.toSet())
        assertTrue(sent.all { it.status == ReferencedPaymentStatus.Pending })

        bank.server.settle("p1")
        bank.server.settle("p2", isRejected = true)
        bank.sync.refresh().getOrThrow()

        val settled = repository.observePayments("chat:").first().associate { it.id to it.status }
        assertEquals(ReferencedPaymentStatus.Completed, settled["p1"])
        assertEquals(ReferencedPaymentStatus.Rejected, settled["p2"])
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

    private suspend fun latest() = bank.allPages(BankingFixture.EVERYDAY).first()

    private fun payment(
        key: String,
        amount: Money,
        from: AccountId = BankingFixture.EVERYDAY,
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
