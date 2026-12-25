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
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.chat.api.ChatRoute
import io.github.patrikstar.plaza.feature.chat.domain.ChatRepository
import io.github.patrikstar.plaza.feature.chat.domain.ContactId
import io.github.patrikstar.plaza.feature.chat.domain.Conversation
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.domain.Message
import io.github.patrikstar.plaza.feature.chat.domain.MessageAuthor
import io.github.patrikstar.plaza.feature.chat.domain.MessageId
import io.github.patrikstar.plaza.feature.chat.domain.MessageText
import io.github.patrikstar.plaza.feature.chat.domain.Reaction
import io.github.patrikstar.plaza.feature.chat.presentation.moneyOf
import io.github.patrikstar.plaza.feature.chat.presentation.toChatDay
import io.github.patrikstar.plaza.feature.chat.presentation.toUi
import io.github.patrikstar.plaza.feature.transfers.api.TransferCards
import io.github.patrikstar.plaza.feature.transfers.api.TransferId
import io.github.patrikstar.plaza.feature.transfers.api.TransferSummary
import io.github.patrikstar.plaza.feature.transfers.api.TransfersRoute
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
 *
 * A message about money has only the transfer's id (ADR-047): amount and status come from [transfers], so an answer to a
 * request shows on its card without another message.
 */
public class ConversationViewModel internal constructor(
    @InjectedParam route: ChatRoute.Conversation,
    private val repository: ChatRepository,
    private val transfers: TransferCards,
    private val today: Today,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<ConversationUiState, ConversationIntent, ConversationEffect>(
    ConversationUiState(input = route.firstText.take(MessageText.MAX_LENGTH)),
) {

    private val id = ConversationId(route.conversationId)
    private val isVisible = MutableStateFlow(false)

    /** The other one in a direct chat: whom money goes to; not something this screen shows. */
    private var person: ContactId? = null
    private val pagingSources = InvalidatingPagingSourceFactory { MessagesPagingSource(repository, id) }

    /** Newest first. Collect once per screen; survives configuration changes (cached in the ViewModel's scope). */
    public val messages: Flow<PagingData<ConversationItem>> =
        Pager(PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false), pagingSourceFactory = pagingSources)
            .flow
            // Before the money is added: a transfer that changes redraws the loaded pages, and loads none again.
            .cachedIn(viewModelScope)
            .combine(transfers.observeAll()) { page, transfers ->
                page.map { it.toItem(transfers) }.withDayHeaders(today())
            }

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
            ConversationIntent.MoneyClicked -> person?.let { person ->
                navigator.navigate(TransfersRoute.WithPerson(person.value, currentState.title))
            }
            is ConversationIntent.PayClicked -> person?.let { person ->
                navigator.navigate(TransfersRoute.PayRequest(intent.transferId, person.value, currentState.title))
            }
            is ConversationIntent.DeclineClicked -> closeRequest { transfers.decline(TransferId(intent.transferId)) }
            is ConversationIntent.CancelRequestClicked ->
                closeRequest { transfers.cancel(TransferId(intent.transferId)) }
            ConversationIntent.BackClicked -> navigator.back()
        }
    }

    private fun changeInput(text: String) {
        val isWriting = text.isNotBlank() && text != currentState.input
        reduce { copy(input = text.take(MessageText.MAX_LENGTH)) }
        if (isWriting) repository.reportTyping(id)
    }

    private fun closeRequest(close: suspend () -> Outcome<Unit>) {
        launchWithLoading {
            close().onError { error ->
                // The other one was first: the card already says what happened.
                if (error.code != TransferCards.REQUEST_CLOSED) showError(error)
            }
        }
    }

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
        person = conversation.person
        reduce {
            copy(
                isLoading = false,
                title = conversation.title,
                isGroup = conversation.isGroup,
                participants = conversation.participants,
                typing = typing,
                isOnline = isOnline,
                canUseMoney = conversation.person != null,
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

    private fun Message.toItem(transfers: Map<TransferId, TransferSummary>) = Dated(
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
            quote = quote?.let { quote ->
                val money = quote.transferId?.let { transfers.moneyOf(it, moneyFormatter) }
                QuoteUi(quote.authorName, quote.text, quote.isDeleted, money)
            },
            reactions = reactions.map { ReactionUi(it.emoji, it.count, it.isMine) },
            canReply = canReply,
            canReact = canReact,
            canChange = canChange,
            money = transferId?.let { transfers.moneyOf(it, moneyFormatter) },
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
