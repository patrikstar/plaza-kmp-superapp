package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.feature.banking.api.CompletedPayment
import io.github.patrikstar.plaza.feature.banking.api.IncomingPayment
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPaymentStatus
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankingErrorCodes
import io.github.patrikstar.plaza.feature.banking.domain.CardNumber
import io.github.patrikstar.plaza.feature.banking.domain.Iban
import io.github.patrikstar.plaza.feature.banking.domain.PaymentId
import io.github.patrikstar.plaza.feature.banking.domain.PaymentRejection
import io.github.patrikstar.plaza.feature.banking.domain.PaymentRequest
import io.github.patrikstar.plaza.feature.banking.domain.PaymentStatus
import io.github.patrikstar.plaza.feature.banking.domain.RecipientAccount
import io.github.patrikstar.plaza.feature.banking.domain.TransactionKind
import io.github.patrikstar.plaza.feature.banking.domain.TransactionQuery
import io.github.patrikstar.plaza.feature.banking.domain.TransferKey
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone

class PaymentsTest {

    private val database = inMemoryDatabase()
    private var nextId = 0
    private var now = Instant.parse("2026-12-20T12:00:00Z")
    private val clock = object : Clock {
        override fun now(): Instant = now
    }
    private val newId = { "id-${(nextId++).toString().padStart(6, '0')}" }

    private val repository = RoomBankingRepository(
        dao = database.bankingDao(),
        transactions = database.transactions(),
        clock = clock,
        timeZone = { TimeZone.UTC },
        newId = newId,
        codes = PaymentCodes(clock) { CODE },
        processingTime = { PROCESSING },
    )

    private val completed = mutableListOf<CompletedPayment>()
    private var handlerAccepts = true
    private val bank = SimulatedRecipientBank(
        dao = database.bankingDao(),
        transactions = database.transactions(),
        clock = clock,
        handler = { payment ->
            completed += payment
            handlerAccepts
        },
        closedAccounts = setOf(CLOSED.iban.value),
        newId = newId,
    )

    @AfterTest
    fun close() {
        database.close()
    }

    @Test
    fun aPaymentIsTakenAtOnceAndPending() = runTest {
        val everyday = account("Everyday")

        val id = repository.sendPayment(payment("p1", everyday, uah(500_00))).getOrThrow()

        val payment = repository.observePayment(id).first()!!
        assertEquals(PaymentStatus.Pending, payment.status)
        assertEquals("Olena Kovalenko", payment.recipientName)
        assertEquals(everyday.balance - uah(500_00), account("Everyday").balance)
        val line = latest(everyday)
        assertEquals(TransactionKind.PaymentOut, line.kind)
        assertEquals(PaymentStatus.Pending, line.paymentStatus)
        assertEquals(id, line.paymentId)
    }

    @Test
    fun theRecipientsBankCompletesItWhenItsTimeComes() = runTest {
        val everyday = account("Everyday")
        val id = repository.sendPayment(payment("p1", everyday, uah(500_00))).getOrThrow()

        assertEquals(0, bank.settleDue())
        now += PROCESSING
        assertEquals(1, bank.settleDue())

        val payment = repository.observePayment(id).first()!!
        assertEquals(PaymentStatus.Completed, payment.status)
        assertEquals(PaymentStatus.Completed, latest(everyday).paymentStatus)
        assertEquals(everyday.balance - uah(500_00), account("Everyday").balance)
    }

    @Test
    fun anotherMiniAppFollowsItsPaymentsByReference() = runTest {
        val everyday = account("Everyday")
        assertTrue(repository.observePayments("chat:").first().isEmpty())
        repository.sendPayment(payment("p1", everyday, uah(500_00)).copy(reference = "chat:1")).getOrThrow()
        repository.sendPayment(payment("p2", everyday, uah(10_00), to = CLOSED).copy(reference = "chat:2")).getOrThrow()
        repository.sendPayment(payment("p3", everyday, uah(20_00)).copy(reference = "split:chat:")).getOrThrow()
        repository.sendPayment(payment("p4", everyday, uah(30_00))).getOrThrow()

        val sent = repository.observePayments("chat:").first()
        assertEquals(setOf("chat:1", "chat:2"), sent.map { it.reference }.toSet())
        assertTrue(sent.all { it.status == ReferencedPaymentStatus.Pending })

        now += PROCESSING
        bank.settleDue()

        val settled = repository.observePayments("chat:").first().associate { it.id to it.status }
        assertEquals(ReferencedPaymentStatus.Completed, settled["p1"])
        assertEquals(ReferencedPaymentStatus.Rejected, settled["p2"])
    }

    @Test
    fun moneyFromAnotherPersonArrivesOnce() = runTest {
        val travel = account("Travel")
        val payment = IncomingPayment("chat:in:1", "Marta", Money(12_50, Currency.EUR))

        assertTrue(repository.receive(payment))
        assertTrue(repository.receive(payment))

        assertEquals(travel.balance + payment.amount, account("Travel").balance)
        assertEquals(TransactionKind.PaymentIn, latest(travel).kind)
        assertEquals("Marta", latest(travel).title)
        assertEquals(setOf("chat:in:1"), repository.observeReceived("chat:").first())
        assertTrue(repository.observeReceived("other:").first().isEmpty())
    }

    @Test
    fun moneyInACurrencyWithoutAnAccountIsNotReceived() = runTest {
        assertFalse(repository.receive(IncomingPayment("chat:in:1", "Marta", Money(5_00, Currency.USD))))
    }

    @Test
    fun aClosedAccountRejectsThePaymentAndTheMoneyComesBack() = runTest {
        val everyday = account("Everyday")
        val id = repository.sendPayment(payment("p1", everyday, uah(500_00), to = CLOSED)).getOrThrow()

        now += PROCESSING
        bank.settleDue()

        val payment = repository.observePayment(id).first()!!
        assertEquals(PaymentStatus.Rejected, payment.status)
        assertEquals(PaymentRejection.AccountClosed, payment.rejection)
        assertEquals(everyday.balance, account("Everyday").balance)
        val refund = latest(everyday)
        assertEquals(TransactionKind.Refund, refund.kind)
        assertEquals(uah(500_00), refund.amount)
        // A second look settles nothing: a payment is settled once.
        assertEquals(0, bank.settleDue())
    }

    @Test
    fun aCompletedPaymentWithAReferenceIsToldUntilAccepted() = runTest {
        val everyday = account("Everyday")
        repository.sendPayment(payment("p1", everyday, uah(300_00), reference = "split:g:a:b")).getOrThrow()
        repository.sendPayment(payment("p2", everyday, uah(200_00))).getOrThrow()
        now += PROCESSING
        bank.settleDue()

        handlerAccepts = false
        bank.deliver()
        handlerAccepts = true
        bank.deliver()
        bank.deliver()

        val expected = CompletedPayment("p1", "split:g:a:b", uah(300_00))
        assertEquals(listOf(expected, expected), completed)
    }

    @Test
    fun aRejectedPaymentIsNeverTold() = runTest {
        repository.sendPayment(payment("p1", account("Everyday"), uah(300_00), to = CLOSED, reference = "split:x"))
            .getOrThrow()
        now += PROCESSING
        bank.settleDue()

        bank.deliver()

        assertTrue(completed.isEmpty())
    }

    @Test
    fun sendingTheSameKeyAgainSendsOnce() = runTest {
        val everyday = account("Everyday")
        val request = payment("p1", everyday, uah(500_00))

        val first = repository.sendPayment(request).getOrThrow()
        val second = repository.sendPayment(request).getOrThrow()
        val conflict = repository.sendPayment(request.copy(amount = uah(600_00)))

        assertEquals(first, second)
        assertEquals(everyday.balance - uah(500_00), account("Everyday").balance)
        assertEquals(BankingErrorCodes.IDEMPOTENCY_CONFLICT, (conflict as Outcome.Failure).error.code)
    }

    @Test
    fun aLargePaymentNeedsItsCode() = runTest {
        val savings = account("Savings")
        val large = payment("p1", savings, uah(20_000_00))

        val withoutCode = repository.sendPayment(large)
        val beforeAsking = repository.sendPayment(large.copy(code = CODE))
        repository.requestPaymentCode(large.key).getOrThrow()
        val wrong = repository.sendPayment(large.copy(code = "000000"))
        val right = repository.sendPayment(large.copy(code = CODE))

        assertEquals(BankingErrorCodes.CODE_REQUIRED, (withoutCode as Outcome.Failure).error.code)
        assertEquals(BankingErrorCodes.CODE_EXPIRED, (beforeAsking as Outcome.Failure).error.code)
        assertEquals(BankingErrorCodes.CODE_INVALID, (wrong as Outcome.Failure).error.code)
        assertEquals(PaymentId("p1"), right.getOrThrow())
    }

    @Test
    fun threeWrongCodesSpendTheCode() = runTest {
        val large = payment("p1", account("Savings"), uah(20_000_00))
        repository.requestPaymentCode(large.key).getOrThrow()

        repeat(BankingErrorCodes.MAX_CODE_ATTEMPTS) { repository.sendPayment(large.copy(code = "000000")) }
        val afterwards = repository.sendPayment(large.copy(code = CODE))

        assertEquals(BankingErrorCodes.CODE_EXPIRED, (afterwards as Outcome.Failure).error.code)
    }

    @Test
    fun anIbanMustTakeTheCurrencyAndTheBalanceMustCoverIt() = runTest {
        val everyday = account("Everyday")
        val german = RecipientAccount.BankAccount(Iban.parse("DE89370400440532013000")!!)

        val wrongCountry = repository.sendPayment(payment("p1", everyday, uah(10_00), to = german))
        repository.requestPaymentCode(TransferKey("p2")).getOrThrow()
        val tooMuch = repository.sendPayment(
            payment("p2", everyday, everyday.balance + uah(1), to = CARD).copy(code = CODE),
        )
        val travel = account("Travel")
        val euroToGermany = repository.sendPayment(payment("p3", travel, Money(10_00, Currency.EUR), to = german))

        assertEquals(BankingErrorCodes.RECIPIENT_CURRENCY, (wrongCountry as Outcome.Failure).error.code)
        assertEquals(BankingErrorCodes.INSUFFICIENT_FUNDS, (tooMuch as Outcome.Failure).error.code)
        assertTrue(euroToGermany is Outcome.Success)
    }

    @Test
    fun aKeptRecipientGoesToTheTopAndIsKeptOncePerAccount() = runTest {
        val before = repository.observeRecipients().first()
        assertEquals(4, before.size)

        repository.sendPayment(payment("p1", account("Everyday"), uah(10_00), to = CARD, keep = true, name = "Ira"))
            .getOrThrow()
        repository.sendPayment(payment("p2", account("Everyday"), uah(10_00), to = CARD, keep = true, name = "Iryna"))
            .getOrThrow()

        val after = repository.observeRecipients().first()
        assertEquals(5, after.size)
        assertEquals("Iryna", after.first().name)
        assertEquals(CARD, after.first().account)
    }

    @Test
    fun aBlankNameIsRefused() = runTest {
        val outcome = repository.sendPayment(payment("p1", account("Everyday"), uah(10_00), name = "  "))

        assertEquals(BankingErrorCodes.RECIPIENT_NAME_REQUIRED, (outcome as Outcome.Failure).error.code)
        assertNull(repository.observePayment(PaymentId("p1")).first())
    }

    @Test
    fun aPaymentAndItsRefundAreFoundByTheirPurpose() = runTest {
        val everyday = account("Everyday")
        repository.sendPayment(payment("p1", everyday, uah(500_00), to = CLOSED, purpose = "Вечеря у Львові"))
            .getOrThrow()
        now += PROCESSING
        bank.settleDue()

        val found = repository.transactionsPage(everyday.id, TransactionQuery(text = "львов"), null, limit = 10)
            .getOrThrow().transactions
        val kinds = found.map { it.kind }

        assertEquals(listOf(TransactionKind.Refund, TransactionKind.PaymentOut), kinds)
    }

    private suspend fun account(name: String): BankAccount =
        repository.observeAccounts().first().first { it.name == name }

    private suspend fun latest(account: BankAccount) =
        repository.transactionsPage(account.id, TransactionQuery(), after = null, limit = 1).getOrThrow()
            .transactions.single()

    private fun payment(
        key: String,
        from: BankAccount,
        amount: Money,
        to: RecipientAccount = OLENA,
        name: String = "Olena Kovalenko",
        reference: String? = null,
        purpose: String? = null,
        keep: Boolean = false,
    ) = PaymentRequest(
        key = TransferKey(key),
        from = from.id,
        recipientName = name,
        recipientAccount = to,
        amount = amount,
        purpose = purpose,
        reference = reference,
        saveRecipient = keep,
    )

    private fun uah(minor: Long) = Money(minor, Currency.UAH)

    private companion object {
        const val CODE = "123456"
        val PROCESSING = 3.seconds
        val OLENA = RecipientAccount.BankAccount(Iban.of("UA", "3220010000026201234509876"))
        val CLOSED = RecipientAccount.BankAccount(Iban.parse(DemoBankingData.CLOSED_ACCOUNT_IBAN)!!)
        val CARD = RecipientAccount.Card(CardNumber(withLuhnCheckDigit("444411112222333")))
    }
}
