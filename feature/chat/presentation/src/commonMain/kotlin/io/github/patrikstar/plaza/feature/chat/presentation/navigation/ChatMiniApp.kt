package io.github.patrikstar.plaza.feature.chat.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.MiniAppBadge
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.chat.domain.ChatRepository
import kotlinx.coroutines.flow.Flow

/** Chat among the mini-apps (ADR-022, ADR-031). [ID] is also the key of its appearance in `chatMiniAppAppearance`. */
public object ChatMiniApp : MiniApp {
    public const val ID: String = "chat"

    override val id: String = ID
    override val entryRoute: Route = ChatRoute.Chats
    override val order: Int = 50
}

/** Unread messages on Chat's tile. */
internal class ChatBadge(repository: ChatRepository) : MiniAppBadge {
    override val id: String = ChatMiniApp.ID
    override val count: Flow<Int> = repository.observeUnreadCount()
}
