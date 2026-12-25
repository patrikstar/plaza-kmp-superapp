package io.github.patrikstar.plaza.feature.chat.presentation.conversation

import androidx.paging.testing.asSnapshot
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.chat.api.ChatRoute
import io.github.patrikstar.plaza.feature.chat.domain.ContactId
import io.github.patrikstar.plaza.feature.chat.domain.MessageAuthor
import io.github.patrikstar.plaza.feature.chat.presentation.MoneyKindUi
import io.github.patrikstar.plaza.feature.chat.presentation.MoneyStatusUi
import io.github.patrikstar.plaza.feature.chat.presentation.MoneyUi
import io.github.patrikstar.plaza.feature.chat.presentation.testing.FakeChatRepository
import io.github.patrikstar.plaza.feature.chat.presentation.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.feature.chat.presentation.testing.FakeTransferCards
import io.github.patrikstar.plaza.feature.chat.presentation.testing.LVIV
import io.github.patrikstar.plaza.feature.chat.presentation.testing.MARTA
import io.github.patrikstar.plaza.feature.chat.presentation.testing.TODAY
import io.github.patrikstar.plaza.feature.chat.presentation.testing.message
import io.github.patrikstar.plaza.feature.transfers.api.TransferCards
import io.github.patrikstar.plaza.feature.transfers.api.TransferId
import io.github.patrikstar.plaza.feature.transfers.api.TransferKind
import io.github.patrikstar.plaza.feature.transfers.api.TransferStatus
import io.github.patrikstar.plaza.feature.transfers.api.TransferSummary
import io.github.patrikstar.plaza.feature.transfers.api.TransfersRoute
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime

/** Money in a direct chat: its messages have only the transfer's id, and Transfers has the rest (ADR-047). */
@OptIn(ExperimentalCoroutinesApi::class)
class ConversationMoneyTest : MainDispatcherTest() {

    private val repository = FakeChatRepository().apply { conversation.value = MARTA }
    private val transfers = FakeTransferCards()
    private val chat = ChatRoute.Conversation(MARTA.id.value)
    private val navigator = Navigator(chat)

    private fun viewModel(conversation: String = MARTA.id.value) =
        ConversationViewModel(
            ChatRoute.Conversation(conversation),
            repository,
            transfers,
            { TODAY },
            FakeMoneyFormatter,
            navigator,
        )

    private fun request(status: TransferStatus, isPayerMe: Boolean = true) = mapOf(
        TransferId("t") to TransferSummary(TransferKind.Request, Money(350_00, Currency.UAH), isPayerMe, status),
    )

    private fun askInMessage() {
        val marta = MessageAuthor.Other(ContactId("marta"), "Marta")
        repository.messages.value =
            listOf(
                message("ask", marta, LocalDateTime(2026, 12, 21, 9, 0), text = "").copy(transferId = TransferId("t")),
            )
    }

    private suspend fun ConversationViewModel.money(): MoneyUi? =
        messages.asSnapshot().filterIsInstance<ConversationItem.Message>().single().money

    @Test
    fun aGroupHasNoMoney() {
        repository.conversation.value = LVIV
        val viewModel = viewModel(LVIV.id.value)

        viewModel.onIntent(ConversationIntent.MoneyClicked)

        assertFalse(viewModel.state.value.canUseMoney)
        assertEquals(chat, navigator.current)
    }

    @Test
    fun moneyOpensTheSheetOfTransfersForThisPerson() {
        val viewModel = viewModel()
        assertTrue(viewModel.state.value.canUseMoney)

        viewModel.onIntent(ConversationIntent.MoneyClicked)

        assertEquals(TransfersRoute.WithPerson("marta", "Marta"), navigator.current)
    }

    @Test
    fun theCardShowsWhatTransfersKnows() = runTest {
        askInMessage()
        val viewModel = viewModel()
        assertEquals(MoneyUi.Unknown, viewModel.money())

        transfers.transfers.value = request(TransferStatus.Open)
        val open = MoneyUi.Known("t", MoneyKindUi.Request, "UAH 35000", MoneyStatusUi.Open, canAnswer = true)
        assertEquals(open, viewModel.money())

        transfers.transfers.value = request(TransferStatus.Completed)
        assertEquals(open.copy(status = MoneyStatusUi.Completed, canAnswer = false), viewModel.money())
    }

    @Test
    fun whatIAskedForICanOnlyTakeBack() = runTest {
        askInMessage()
        transfers.transfers.value = request(TransferStatus.Open, isPayerMe = false)
        val viewModel = viewModel()

        val money = assertIs<MoneyUi.Known>(viewModel.money())
        assertTrue(money.canCancel)
        assertFalse(money.canAnswer)

        viewModel.onIntent(ConversationIntent.CancelRequestClicked("t"))
        assertEquals(listOf("t"), transfers.cancelled)
    }

    @Test
    fun whatIAmAskedForCanBePaidOrDeclined() {
        val viewModel = viewModel()

        viewModel.onIntent(ConversationIntent.DeclineClicked("t"))
        assertEquals(listOf("t"), transfers.declined)
        assertEquals(chat, navigator.current)

        viewModel.onIntent(ConversationIntent.PayClicked("t"))
        assertEquals(TransfersRoute.PayRequest("t", "marta", "Marta"), navigator.current)
    }

    @Test
    fun aRequestAnsweredMeanwhileIsNoErrorButALostConnectionIs() {
        val viewModel = viewModel()

        transfers.failure = AppError(TransferCards.REQUEST_CLOSED)
        viewModel.onIntent(ConversationIntent.DeclineClicked("t"))
        assertNull(viewModel.overlays.value.dialog)

        transfers.failure = AppError(ClientErrorCodes.NO_CONNECTION)
        viewModel.onIntent(ConversationIntent.DeclineClicked("t"))
        assertEquals(ScreenDialog.NoInternet, viewModel.overlays.value.dialog)
    }
}
