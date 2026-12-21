package io.github.patrikstar.plaza.feature.chat.presentation.conversation

import androidx.lifecycle.viewModelScope
import androidx.paging.InvalidatingPagingSourceFactory
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.insertSeparators
import androidx.paging.map
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.chat.domain.ChatRepository
import io.github.patrikstar.plaza.feature.chat.domain.Conversation
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.domain.DemoConnection
import io.github.patrikstar.plaza.feature.chat.domain.Message
import io.github.patrikstar.plaza.feature.chat.domain.MessageAuthor
import io.github.patrikstar.plaza.feature.chat.domain.MessageId
import io.github.patrikstar.plaza.feature.chat.domain.MessageText
import io.github.patrikstar.plaza.feature.chat.presentation.toChatDay
import io.github.patrikstar.plaza.feature.chat.presentation.toUi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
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
    connection: DemoConnection,
    private val today: Today,
    private val navigator: Navigator,
) : MviViewModel<ConversationUiState, ConversationIntent, ConversationEffect>(ConversationUiState()) {

    private val id = ConversationId(conversationId)
    private val isVisible = MutableStateFlow(false)
    private val pagingSources = InvalidatingPagingSourceFactory { MessagesPagingSource(repository, id) }

    /** Newest first. Collect once per screen; survives configuration changes (cached in the ViewModel's scope). */
    public val messages: Flow<PagingData<ConversationItem>> =
        Pager(PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false), pagingSourceFactory = pagingSources)
            .flow
            .map { page -> page.map { it.toItem() }.withDayHeaders(today()) }
            .cachedIn(viewModelScope)

    init {
        combine(
            repository.observeConversation(id),
            repository.observeTyping(),
            connection.isOnline,
        ) { conversation, typing, isOnline -> Triple(conversation, typing[id].orEmpty(), isOnline) }
            .observeScreenContent(
                onBack = { navigator.back() },
                onValue = { (conversation, typing, isOnline) ->
                    if (conversation == null) showNotFound() else show(conversation, typing, isOnline)
                },
            )
        repository.observeMessageChanges()
            .onEach { pagingSources.invalidate() }
            .launchIn(viewModelScope)
        combine(repository.observeUnreadCount(id), isVisible) { unread, isVisible -> isVisible && unread > 0 }
            .filter { it }
            // A failure is not worth a dialog: the messages stay unread, and the next one tries again.
            .onEach { repository.markRead(id) }
            .launchIn(viewModelScope)
    }

    override fun onIntent(intent: ConversationIntent) {
        when (intent) {
            is ConversationIntent.VisibilityChanged -> isVisible.value = intent.isVisible
            is ConversationIntent.InputChanged -> reduce { copy(input = intent.text.take(MessageText.MAX_LENGTH)) }
            ConversationIntent.SendClicked -> send()
            is ConversationIntent.RetryClicked -> viewModelScope.launch {
                repository.retryMessage(MessageId(intent.messageId)).onError(::showError)
            }
            ConversationIntent.BackClicked -> navigator.back()
        }
    }

    private fun show(conversation: Conversation, typing: List<String>, isOnline: Boolean) = reduce {
        copy(
            isLoading = false,
            title = conversation.title,
            isGroup = conversation.isGroup,
            participants = conversation.participants,
            typing = typing,
            isOnline = isOnline,
        )
    }

    /** The field empties at once, so a second tap has nothing to send; a failure puts the text back. */
    private fun send() {
        if (!currentState.canSend) return
        val text = currentState.input
        reduce { copy(input = "") }
        viewModelScope.launch {
            repository.sendMessage(id, text).onError { error ->
                reduce { if (input.isEmpty()) copy(input = text) else this }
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
