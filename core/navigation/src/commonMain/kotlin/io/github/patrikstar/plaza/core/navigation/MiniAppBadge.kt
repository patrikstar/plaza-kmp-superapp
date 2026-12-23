package io.github.patrikstar.plaza.core.navigation

import kotlinx.coroutines.flow.Flow

/**
 * A number on a mini-app's icon (ADR-031), such as Chat's unread messages. A mini-app that has one binds it in Koin
 * (`bind MiniAppBadge::class`) next to its [MiniApp]; the others bind nothing.
 */
public interface MiniAppBadge {
    /** [MiniApp.id] of the mini-app it belongs to. */
    public val id: String

    /** Not shown while `0`. */
    public val count: Flow<Int>
}
