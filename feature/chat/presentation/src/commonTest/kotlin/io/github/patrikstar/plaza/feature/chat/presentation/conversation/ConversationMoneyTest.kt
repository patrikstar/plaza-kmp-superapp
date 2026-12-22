package io.github.patrikstar.plaza.feature.chat.presentation.conversation

import androidx.paging.testing.asSnapshot
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.chat.domain.ContactId
import io.github.patrikstar.plaza.feature.chat.domain.MessageAuthor
import io.github.patrikstar.plaza.feature.chat.domain.MessageId
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCard
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCardKind
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCardStatus
import io.github.patrikstar.plaza.feature.chat.domain.PaymentReference
import io.github.patrikstar.plaza.feature.chat.presentation.MoneyKindUi
import io.github.patrikstar.plaza.feature.chat.presentation.MoneyStatusUi
import io.github.patrikstar.plaza.feature.chat.presentation.MoneyUi
import io.github.patrikstar.plaza.feature.chat.presentation.navigation.ChatPayment
import io.github.patrikstar.plaza.feature.chat.presentation.navigation.ChatRoute
import io.github.patrikstar.plaza.feature.chat.presentation.testing.FakeChatRepository
import io.github.patrikstar.plaza.feature.chat.presentation.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.feature.chat.presentation.testing.LVIV
import io.github.patrikstar.plaza.feature.chat.presentation.testing.MARTA
import io.github.patrikstar.plaza.feature.chat.presentation.testing.TODAY
import io.github.patrikstar.plaza.feature.chat.presentation.testing.message
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime

/** Sending and asking for money in a direct chat. */
@OptIn(ExperimentalCoroutinesApi::class)
class ConversationMoneyTest : MainDispatcherTest() {

    private val repository = FakeChatRepository()
    private val payments = mutableListOf<ChatPayment>()
    private val amount = Money(350_00, Currency.UAH)

    private fun viewModel(conversation: String = MARTA.id.value) = ConversationViewModel(
        conversation,
        repository,
        { TODAY },
        FakeMoneyFormatter,
        payFromChat = { payments += it },
        navigator = Navigator(ChatRoute.Conversation(conversation)),
    )

    private fun askedForMoney(status: MoneyCardStatus) = message(
        "ask",
        MessageAuthor.Other(ContactId("marta"), "Marta"),
        LocalDateTime(2026, 12, 21, 9, 0),
        text = "",
    ).copy(money = MoneyCard(MoneyCardKind.Request, amount, status))

    @Test
    fun aGroupHasNoMoney() {
        val viewModel = viewModel(LVIV.id.value)

        viewModel.onIntent(ConversationIntent.MoneyClicked)

        assertNull(viewModel.state.value.moneyForm)
    }

    @Test
    fun aDirectChatHasNoMoneyWhileItCantReachTheOther() {
        repository.conversation.value = MARTA.copy(canUseMoney = false)
        val viewModel = viewModel()

        viewModel.onIntent(ConversationIntent.MoneyClicked)

        assertNull(viewModel.state.value.moneyForm)
    }

    @Test
    fun sendingGoesOnInBankingWithAReferenceToThisChat() {
        repository.conversation.value = MARTA
        val viewModel = viewModel()
        viewModel.onIntent(ConversationIntent.MoneyClicked)
        viewModel.onIntent(ConversationIntent.MoneyCurrencySelected("EUR"))
        viewModel.onIntent(ConversationIntent.MoneyAmountChanged("12,5"))

        viewModel.onIntent(ConversationIntent.SendMoneyClicked)

        val payment = payments.single()
        assertEquals("Marta", payment.recipientName)
        assertEquals(MARTA.account, payment.recipientAccount)
        assertEquals(Money(12_50, Currency.EUR), payment.amount)
        val reference = assertIs<PaymentReference.Transfer>(PaymentReference.parse(payment.reference))
        assertEquals(MARTA.id, reference.conversationId)
        assertNull(viewModel.state.value.moneyForm)
    }

    @Test
    fun aWrongAmountStaysInTheFormWithItsError() {
        repository.conversation.value = MARTA
        val viewModel = viewModel()
        viewModel.onIntent(ConversationIntent.MoneyClicked)

        viewModel.onIntent(ConversationIntent.SendMoneyClicked)
        assertEquals(AmountInputError.Required, viewModel.state.value.moneyForm?.error)
        viewModel.onIntent(ConversationIntent.MoneyAmountChanged("0"))
        assertNull(viewModel.state.value.moneyForm?.error)
        viewModel.onIntent(ConversationIntent.RequestMoneyClicked)

        assertEquals(AmountInputError.NotPositive, viewModel.state.value.moneyForm?.error)
        assertTrue(payments.isEmpty() && repository.requested.isEmpty())
    }

    @Test
    fun aRequestStaysInTheChat() {
        repository.conversation.value = MARTA
        val viewModel = viewModel()
        viewModel.onIntent(ConversationIntent.MoneyClicked)
        viewModel.onIntent(ConversationIntent.MoneyAmountChanged("350"))

        viewModel.onIntent(ConversationIntent.RequestMoneyClicked)

        assertEquals(listOf(amount), repository.requested)
        assertNull(viewModel.state.value.moneyForm)
        assertTrue(payments.isEmpty())
    }

    @Test
    fun whatIAmAskedForCanBePaidOnce() = runTest {
        repository.conversation.value = MARTA
        repository.messages.value = listOf(askedForMoney(MoneyCardStatus.Open))
        val viewModel = viewModel()
        val item = viewModel.messages.asSnapshot().filterIsInstance<ConversationItem.Message>().single()
        assertEquals(MoneyUi(MoneyKindUi.Request, "UAH 35000", MoneyStatusUi.Open), item.money)
        assertTrue(item.canPay)

        viewModel.onIntent(ConversationIntent.PayClicked("ask"))
        repository.messages.value = listOf(askedForMoney(MoneyCardStatus.Pending))
        viewModel.onIntent(ConversationIntent.PayClicked("ask"))

        assertEquals(amount, payments.single().amount)
        assertEquals(PaymentReference.PaidRequest(MessageId("ask")).value, payments.single().reference)
    }
}
