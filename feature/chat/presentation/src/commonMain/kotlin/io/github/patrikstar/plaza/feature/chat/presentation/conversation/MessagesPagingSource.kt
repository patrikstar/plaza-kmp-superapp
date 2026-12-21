package io.github.patrikstar.plaza.feature.chat.presentation.conversation

import androidx.paging.PagingSource
import androidx.paging.PagingState
import io.github.patrikstar.plaza.core.common.outcome.AppErrorException
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.chat.domain.ChatRepository
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.domain.Message
import io.github.patrikstar.plaza.feature.chat.domain.MessageCursor

/** Where to load from ([after] `null`: the newest), and at least how much. */
internal data class MessagesKey(val after: MessageCursor?, val minSize: Int = 0)

/**
 * Paging 3 over the repository's keyset pages, newest first (ADR-029, ADR-031). A chat reloads often: with every new
 * message and every status. So a reload brings back as many messages as were loaded: with only the first page, someone
 * reading older messages would be thrown back to the newest.
 */
internal class MessagesPagingSource(
    private val repository: ChatRepository,
    private val conversationId: ConversationId,
) : PagingSource<MessagesKey, Message>() {

    override suspend fun load(params: LoadParams<MessagesKey>): LoadResult<MessagesKey, Message> {
        val key = params.key ?: MessagesKey(after = null)
        return when (
            val page = repository.messagesPage(conversationId, key.after, maxOf(params.loadSize, key.minSize))
        ) {
            is Outcome.Success -> LoadResult.Page(
                data = page.value.messages,
                prevKey = null,
                nextKey = page.value.next?.let { MessagesKey(after = it) },
            )
            is Outcome.Failure -> LoadResult.Error(AppErrorException(page.error))
        }
    }

    override fun getRefreshKey(state: PagingState<MessagesKey, Message>): MessagesKey =
        MessagesKey(after = null, minSize = state.pages.sumOf { it.data.size })
}
