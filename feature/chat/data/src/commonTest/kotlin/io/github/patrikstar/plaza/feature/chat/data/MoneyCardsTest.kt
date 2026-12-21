package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPayment
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPaymentStatus
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.domain.Message
import io.github.patrikstar.plaza.feature.chat.domain.MessageId
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCard
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCardKind
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCardStatus
import io.github.patrikstar.plaza.feature.chat.domain.PaymentReference
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class MoneyCardsTest {

    private val chat = ChatFixture()
    private val repository = chat.repository
    private val amount = Money(350_00, Currency.UAH)
    private lateinit var id: ConversationId

    @AfterTest
    fun close() = chat.database.close()

    private suspend fun openChat() {
        repository.observeConversations().first()
        id = chat.openDirectChat("demo-marta")
    }

    private suspend fun newest(): Message = chat.messages(id).first()

    private fun payment(reference: PaymentReference, status: ReferencedPaymentStatus, paymentId: String = "p1") =
        ReferencedPayment(paymentId, reference.value, amount, status)

    private val transfer get() = PaymentReference.Transfer(id, MessageId("m1"))

    @Test
    fun referencesAreReadBack() {
        val all = listOf(
            PaymentReference.Transfer(ConversationId("direct:demo-marta"), MessageId("m1")),
            PaymentReference.PaidRequest(MessageId("m1")),
            PaymentReference.PaidToMe(MessageId("m1")),
        )

        assertEquals(all, all.map { PaymentReference.parse(it.value) })
        assertTrue(all.all { it.value.startsWith(PaymentReference.PREFIX) })
        assertNull(PaymentReference.parse("split:lviv:me:olena"))
        assertNull(PaymentReference.parse("chat:transfer:m1"))
    }

    @Test
    fun aPaymentGetsItsCardOnceAndTheCardFollowsIt() = runTest {
        openChat()
        repeat(2) { chat.moneyCards.show(listOf(payment(transfer, ReferencedPaymentStatus.Pending))) }

        assertEquals("m1", newest().id.value)
        assertEquals(MoneyCard(MoneyCardKind.Transfer, amount, MoneyCardStatus.Pending), newest().money)
        assertEquals(1, chat.messages(id).count { it.money != null })
        chat.outbox.sendQueued()
        assertEquals(SentMoney(amount, isRequest = false), chat.remote.sent.single().money)

        repeat(2) { chat.moneyCards.show(listOf(payment(transfer, ReferencedPaymentStatus.Completed))) }
        chat.outbox.sendQueued()

        assertEquals(MoneyCardStatus.Completed, newest().money?.status)
        assertEquals(
            listOf(OutgoingAction.PaymentSettled(id.value, "m1", isCompleted = true)),
            chat.remote.actions.drop(1),
        )
    }

    @Test
    fun aPaymentThatSettledWhileTheAppWasClosedGetsItsCardToo() = runTest {
        openChat()

        chat.moneyCards.show(listOf(payment(transfer, ReferencedPaymentStatus.Rejected)))
        chat.outbox.sendQueued()

        assertEquals(MoneyCardStatus.Rejected, newest().money?.status)
        assertIs<OutgoingAction.Message>(chat.remote.actions[0])
        assertEquals(OutgoingAction.PaymentSettled(id.value, "m1", isCompleted = false), chat.remote.actions[1])
    }

    @Test
    fun offlineACardWaitsAndIsNeverNotSent() = runTest {
        openChat()
        chat.remote.answer = { Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION)) }
        chat.moneyCards.show(listOf(payment(transfer, ReferencedPaymentStatus.Pending)))
        chat.clock += OutboxSender.GIVE_UP_AFTER + OutboxSender.GIVE_UP_AFTER

        assertFalse(chat.outbox.sendQueued())

        assertEquals(MessageStatus.Sending, newest().status)
    }

    @Test
    fun aRequestIsPaidWhenTheMoneyArrives() = runTest {
        openChat()
        assertIs<Outcome.Success<Unit>>(repository.requestMoney(id, amount))
        chat.outbox.sendQueued()
        val request = newest()
        assertEquals(MoneyCard(MoneyCardKind.Request, amount, MoneyCardStatus.Open), request.money)
        assertFalse(request.canPay)
        assertEquals(SentMoney(amount, isRequest = true), chat.remote.sent.single().money)

        chat.moneyCards.showReceived(setOf(PaymentReference.PaidToMe(request.id).value, "chat:other"))

        assertEquals(MoneyCardStatus.Completed, newest().money?.status)
        assertEquals(0, chat.dao.observeOutboxSize().first())
    }

    @Test
    fun aRequestToMeCanBePaidAgainAfterThePaymentCameBack() = runTest {
        openChat()
        chat.receiver.receive(
            ChatEvent.MessageReceived(id.value, "ask", "demo-marta", "", requestedAmount = amount),
        )
        assertTrue(newest().canPay)
        val reference = PaymentReference.PaidRequest(MessageId("ask"))

        chat.moneyCards.show(listOf(payment(reference, ReferencedPaymentStatus.Pending)))
        assertFalse(newest().canPay)
        val cameBack = payment(reference, ReferencedPaymentStatus.Rejected)
        chat.moneyCards.show(listOf(cameBack))
        assertTrue(newest().canPay)

        chat.moneyCards.show(listOf(cameBack, payment(reference, ReferencedPaymentStatus.Pending, "p2")))
        assertEquals(MoneyCardStatus.Pending, newest().money?.status)
        chat.moneyCards.show(listOf(cameBack, payment(reference, ReferencedPaymentStatus.Completed, "p2")))
        assertEquals(MoneyCardStatus.Completed, newest().money?.status)
        assertFalse(newest().canPay)
    }

    @Test
    fun moneyCantBeChangedButCanBeQuoted() = runTest {
        openChat()
        chat.moneyCards.show(listOf(payment(transfer, ReferencedPaymentStatus.Pending)))
        val card = newest()

        assertFalse(card.canChange)
        assertIs<Outcome.Failure>(repository.deleteMessage(card.id))
        assertIs<Outcome.Failure>(repository.editMessage(card.id, "Hi"))
        repository.sendMessage(id, "For lunch", replyTo = card.id)
        assertEquals(amount, newest().quote?.money?.amount)
    }

    @Test
    fun demoContactsHaveValidCardNumbersToSendMoneyTo() = runTest {
        repository.observeConversations().first()
        for (contact in DemoChats.contacts) {
            val account =
                assertNotNull(repository.observeConversation(chat.openDirectChat(contact.id)).first()?.account)
            assertEquals(16, account.length)
            assertEquals(0, luhnSum(account) % 10, account)
        }
    }

    private fun luhnSum(digits: String) = digits.reversed().mapIndexed { index, digit ->
        val value = digit.digitToInt() * if (index % 2 == 1) 2 else 1
        if (value > 9) value - 9 else value
    }.sum()
}
