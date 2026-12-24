package io.github.patrikstar.plaza.feature.chat.presentation.conversation

import androidx.lifecycle.viewModelScope
import androidx.paging.InvalidatingPagingSourceFactory
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.insertSeparators
import androidx.paging.map
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.chat.domain.ChatRepository
import io.github.patrikstar.plaza.feature.chat.domain.Conversation
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.domain.Message
import io.github.patrikstar.plaza.feature.chat.domain.MessageAuthor
import io.github.patrikstar.plaza.feature.chat.domain.MessageId
import io.github.patrikstar.plaza.feature.chat.domain.MessageText
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCard
import io.github.patrikstar.plaza.feature.chat.domain.PaymentReference
import io.github.patrikstar.plaza.feature.chat.domain.Reaction
import io.github.patrikstar.plaza.feature.chat.presentation.navigation.ChatPayment
import io.github.patrikstar.plaza.feature.chat.presentation.navigation.PayFromChat
import io.github.patrikstar.plaza.feature.chat.presentation.toChatDay
import io.github.patrikstar.plaza.feature.chat.presentation.toUi
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.koin.core.annotation.InjectedParam

/**
 * One conversation (ADR-031). Sending only writes to the database, so it is instant and works offline; the message's
 * way to the other side shows up as its status, through the same pages as everything else.
 */
public class ConversationViewModel internal constructor(
    @InjectedParam conversationId: String,
    private val repository: ChatRepository,
    private val today: Today,
    private val moneyFormatter: MoneyFormatter,
    private val payFromChat: PayFromChat,
    private val navigator: Navigator,
) : MviViewModel<ConversationUiState, ConversationIntent, ConversationEffect>(ConversationUiState()) {

    private val id = ConversationId(conversationId)
    private val isVisible = MutableStateFlow(false)

    /** Of the other person, for Banking; not something this screen shows. */
    private var account: String? = null
    private val pagingSources = InvalidatingPagingSourceFactory { MessagesPagingSource(repository, id) }

    /** Newest first. Collect once per screen; survives configuration changes (cached in the ViewModel's scope). */
    public val messages: Flow<PagingData<ConversationItem>> =
        Pager(PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false), pagingSourceFactory = pagingSources)
            .flow
            .map { page -> page.map { it.toItem() }.withDayHeaders(today()) }
            .cachedIn(viewModelScope)

    init {
        val content = combine(
            repository.observeConversation(id),
            repository.observeTyping(),
            repository.observeIsOnline(),
        ) { conversation, typing, isOnline -> Triple(conversation, typing[id].orEmpty(), isOnline) }
        // Together, so that a failure of any of them is shown, and Retry starts them all again.
        merge(content, reloadChangedMessages(), markVisibleRead())
            .observeScreenContent(
                onBack = { navigator.back() },
                onValue = { (conversation, typing, isOnline) ->
                    if (conversation == null) showNotFound() else show(conversation, typing, isOnline)
                },
            )
    }

    private fun reloadChangedMessages(): Flow<Nothing> =
        repository.observeMessageChanges().transform { pagingSources.invalidate() }

    private fun markVisibleRead(): Flow<Nothing> =
        combine(repository.observeUnreadCount(id), isVisible) { unread, isVisible -> isVisible && unread > 0 }
            .filter { it }
            // A failure to mark is not worth a dialog: the messages stay unread, and the next one tries again.
            .transform { repository.markRead(id) }

    override fun onIntent(intent: ConversationIntent) {
        when (intent) {
            is ConversationIntent.VisibilityChanged -> isVisible.value = intent.isVisible
            is ConversationIntent.InputChanged -> changeInput(intent.text)
            ConversationIntent.SendClicked -> send()
            is ConversationIntent.RetryClicked -> viewModelScope.launch {
                repository.retryMessage(MessageId(intent.messageId)).onError(::showError)
            }
            is ConversationIntent.MessageMenuOpened -> openMenu(intent.message)
            ConversationIntent.MessageMenuDismissed -> reduce { copy(menu = null) }
            is ConversationIntent.ReactionClicked -> react(intent.message, intent.emoji)
            is ConversationIntent.ReplyClicked -> reply(intent.message)
            is ConversationIntent.EditClicked -> edit(intent.message)
            is ConversationIntent.DeleteClicked -> {
                reduce { copy(menu = null) }
                showDialog(ConversationDialog.ConfirmDelete(intent.messageId))
            }
            is ConversationIntent.DeleteConfirmed -> delete(intent.messageId)
            ConversationIntent.DraftCancelled -> reduce { withoutDraft() }
            ConversationIntent.MoneyClicked -> if (currentState.canUseMoney) {
                val currencies = MoneyCard.Currencies.map { it.code }
                reduce { copy(moneyForm = MoneyForm(currencyCode = currencies.first(), currencies = currencies)) }
            }
            ConversationIntent.MoneyFormDismissed -> reduce { copy(moneyForm = null) }
            is ConversationIntent.MoneyAmountChanged ->
                changeMoneyForm { copy(amount = intent.text, error = null) }
            is ConversationIntent.MoneyCurrencySelected ->
                changeMoneyForm { copy(currencyCode = intent.code, error = null) }
            ConversationIntent.SendMoneyClicked -> withTypedAmount { amount ->
                pay(amount, PaymentReference.Transfer(id, MessageId(Uuid.random().toString())))
            }
            ConversationIntent.RequestMoneyClicked -> withTypedAmount(::requestMoney)
            is ConversationIntent.PayClicked -> payRequest(MessageId(intent.messageId))
            ConversationIntent.BackClicked -> navigator.back()
        }
    }

    private fun changeInput(text: String) {
        val isWriting = text.isNotBlank() && text != currentState.input
        reduce { copy(input = text.take(MessageText.MAX_LENGTH)) }
        if (isWriting) repository.reportTyping(id)
    }

    private fun changeMoneyForm(change: MoneyForm.() -> MoneyForm) =
        reduce { copy(moneyForm = moneyForm?.change()) }

    /** Closes the form and goes on with its amount, or shows what is wrong with it. */
    private fun withTypedAmount(action: (Money) -> Unit) {
        val form = currentState.moneyForm ?: return
        val currency = MoneyCard.Currencies.first { it.code == form.currencyCode }
        when (val amount = AmountParser.parse(form.amount, currency)) {
            is AmountParseResult.Invalid -> changeMoneyForm { copy(error = amount.error) }
            is AmountParseResult.Valid -> {
                reduce { copy(moneyForm = null) }
                action(amount.money)
            }
        }
    }

    private fun requestMoney(amount: Money) {
        viewModelScope.launch { repository.requestMoney(id, amount).onError(::showError) }
    }

    /** By the stored message, not the one on screen: it may have been paid since that was drawn. */
    private fun payRequest(messageId: MessageId) {
        viewModelScope.launch {
            when (val amount = repository.amountToPay(messageId)) {
                is Outcome.Success -> amount.value?.let { pay(it, PaymentReference.PaidRequest(messageId)) }
                is Outcome.Failure -> showError(amount.error)
            }
        }
    }

    private fun pay(amount: Money, reference: PaymentReference) =
        payFromChat.open(ChatPayment(currentState.title, account, amount, reference.value))

    private fun openMenu(message: ConversationItem.Message) {
        if (!message.hasMenu) return
        val mine = message.myReaction()
        val choices = if (message.canReact) {
            Reaction.Choices.map {
                ReactionChoice(it, isMine = it == mine)
            }
        } else {
            emptyList()
        }
        reduce { copy(menu = MessageMenu(message, choices)) }
    }

    private fun react(message: ConversationItem.Message, emoji: String) {
        reduce { copy(menu = null) }
        val isTakenBack = message.myReaction() == emoji
        viewModelScope.launch {
            repository.react(MessageId(message.id), emoji.takeUnless { isTakenBack }).onError(::showError)
        }
    }

    private fun ConversationItem.Message.myReaction(): String? = reactions.firstOrNull { it.isMine }?.emoji

    private fun reply(message: ConversationItem.Message) = reduce {
        withoutDraft().copy(
            menu = null,
            draft = Draft.Reply(message.id, message.authorName, message.text, message.money),
        )
    }

    private fun edit(message: ConversationItem.Message) = reduce {
        val plain = withoutDraft()
        plain.copy(
            menu = null,
            draft = Draft.Edit(message.id, message.text, inputBefore = plain.input),
            input = message.text,
        )
    }

    private fun delete(messageId: String) {
        dismiss<ConversationDialog.ConfirmDelete>()
        reduce { if (draft?.messageId == messageId) withoutDraft() else this }
        viewModelScope.launch { repository.deleteMessage(MessageId(messageId)).onError(::showError) }
    }

    private fun ConversationUiState.withoutDraft() = copy(
        draft = null,
        input = (draft as? Draft.Edit)?.inputBefore ?: input,
    )

    private fun show(conversation: Conversation, typing: List<String>, isOnline: Boolean) {
        account = conversation.account
        reduce {
            copy(
                isLoading = false,
                title = conversation.title,
                isGroup = conversation.isGroup,
                participants = conversation.participants,
                typing = typing,
                isOnline = isOnline,
                canUseMoney = conversation.canUseMoney,
            )
        }
    }

    /** The field empties at once, so a second tap has nothing to send; a failure puts the text back. */
    private fun send() {
        if (!currentState.canSend) return
        val text = currentState.input
        val draft = currentState.draft
        val after = if (draft is Draft.Edit) draft.inputBefore else ""
        reduce { copy(input = after, draft = null) }
        viewModelScope.launch {
            val result = when (draft) {
                is Draft.Edit -> repository.editMessage(MessageId(draft.messageId), text)
                is Draft.Reply -> repository.sendMessage(id, text, replyTo = MessageId(draft.messageId))
                null -> repository.sendMessage(id, text)
            }
            result.onError { error ->
                reduce { if (input == after && this.draft == null) copy(input = text, draft = draft) else this }
                showError(error)
            }
        }
    }

    private fun Message.toItem() = Dated(
        date = sentAt.date,
        item = ConversationItem.Message(
            id = id.value,
            text = text,
            myStatus = (author as? MessageAuthor.Me)?.status?.toUi(),
            authorName = (author as? MessageAuthor.Other)?.name,
            hour = sentAt.hour,
            minute = sentAt.minute,
            isEdited = isEdited,
            isDeleted = isDeleted,
            quote = quote?.let { QuoteUi(it.authorName, it.text, it.isDeleted, it.money?.toUi(moneyFormatter)) },
            reactions = reactions.map { ReactionUi(it.emoji, it.count, it.isMine) },
            canReply = canReply,
            canReact = canReact,
            canChange = canChange,
            money = money?.toUi(moneyFormatter),
            canPay = canPay,
        ),
    )

    internal companion object {
        const val PAGE_SIZE: Int = 30
    }
}

/** A row with its date, so headers can be put between days. */
private class Dated(val date: LocalDate, val item: ConversationItem)

/** Newest first, so a day's header comes after its oldest message: drawn from the bottom up, that is above it. */
private fun PagingData<Dated>.withDayHeaders(today: LocalDate): PagingData<ConversationItem> = this
    .insertSeparators { newer: Dated?, older: Dated? ->
        if (newer != null && newer.date != older?.date) {
            Dated(newer.date, ConversationItem.DayHeader(newer.date.toChatDay(today)))
        } else {
            null
        }
    }
    .map { it.item }
