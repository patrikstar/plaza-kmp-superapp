package io.github.patrikstar.plaza.feature.chat.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.AppTab
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.chat.api.ChatRoute
import io.github.patrikstar.plaza.feature.chat.domain.ChatRepository
import kotlinx.coroutines.flow.Flow

/** Chat among the tabs, with its unread messages (ADR-045). [ID] is also the key of its appearance in `chatTabAppearance`. */
public class ChatTab internal constructor(repository: ChatRepository) : AppTab {
    override val id: String = ID
    override val route: Route = ChatRoute.Chats
    override val order: Int = 20
    override val count: Flow<Int> = repository.observeUnreadCount()

    public companion object {
        public const val ID: String = "chat"
    }
}
