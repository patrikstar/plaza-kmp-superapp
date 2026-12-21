package io.github.patrikstar.plaza.feature.chat.presentation.navigation

import io.github.patrikstar.plaza.feature.chat.domain.ConversationId

/** The chat of a Split group, for the app graph: how a conversation's id is made stays inside Chat (ADR-031). */
public fun splitGroupChatRoute(groupId: String): ChatRoute =
    ChatRoute.Conversation(ConversationId.splitGroup(groupId).value)
