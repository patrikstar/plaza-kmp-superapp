package io.github.patrikstar.plaza.feature.chat.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.ModalRoute
import io.github.patrikstar.plaza.core.navigation.Route

/** Public, not `internal` (ADR-008): the SwiftUI app maps routes to views in Swift. */
public sealed interface ChatRoute : Route {
    /** Chat's start screen: my conversations. */
    public data object Chats : ChatRoute

    /** Whom to write to. */
    public data object NewChat : ChatRoute, ModalRoute

    public data class Conversation(val conversationId: String) : ChatRoute
}
