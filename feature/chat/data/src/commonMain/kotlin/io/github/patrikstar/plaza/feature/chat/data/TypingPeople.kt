package io.github.patrikstar.plaza.feature.chat.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Who is writing right now: contact ids by conversation id. In memory only: worth nothing after a restart. */
internal class TypingPeople {
    private val mutableByConversation = MutableStateFlow(emptyMap<String, Set<String>>())

    val byConversation: StateFlow<Map<String, Set<String>>> = mutableByConversation.asStateFlow()

    fun set(conversationId: String, contactId: String, isTyping: Boolean) {
        mutableByConversation.update { all ->
            val old = all[conversationId].orEmpty()
            val new = if (isTyping) old + contactId else old - contactId
            if (new.isEmpty()) all - conversationId else all + (conversationId to new)
        }
    }

    fun clear() {
        mutableByConversation.value = emptyMap()
    }
}
