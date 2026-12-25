package io.github.patrikstar.plaza.feature.chat.api

import io.github.patrikstar.plaza.core.navigation.ModalRoute
import io.github.patrikstar.plaza.core.navigation.Route

/**
 * The screens of Chat. Here and not in `presentation`: any feature may open them (ADR-050). Public, not `internal`
 * (ADR-008): the SwiftUI app maps routes to views in Swift.
 */
public sealed interface ChatRoute : Route {
    /** Chat's start screen: my conversations. */
    public data object Chats : ChatRoute

    /** Whom to write to. */
    public data object NewChat : ChatRoute, ModalRoute

    /** @property firstText what the field starts with; the user sends it, changes it or deletes it. */
    public data class Conversation(val conversationId: String, val firstText: String = "") : ChatRoute
}
