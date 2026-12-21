package io.github.patrikstar.plaza.feature.chat.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.chat.presentation.navigation.ChatRoute
import io.github.patrikstar.plaza.feature.chat.ui.chats.ChatsRoute
import io.github.patrikstar.plaza.feature.chat.ui.conversation.ConversationRoute
import io.github.patrikstar.plaza.feature.chat.ui.newchat.NewChatRoute

/** Every `ChatRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen"). */
public fun EntryProviderScope<Route>.chatEntries() {
    entry<ChatRoute.Chats> { ChatsRoute() }
    entry<ChatRoute.NewChat> { NewChatRoute() }
    entry<ChatRoute.Conversation> { route -> ConversationRoute(conversationId = route.conversationId) }
}
