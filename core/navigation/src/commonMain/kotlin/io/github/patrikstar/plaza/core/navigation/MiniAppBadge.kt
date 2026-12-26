package io.github.patrikstar.plaza.core.navigation

import kotlinx.coroutines.flow.Flow

/**
 * A number on a mini-app's icon on the main screen (ADR-045 amendment, ADR-052), such as the subscriptions paid today. A
 * mini-app that has one binds it in Koin (`bind MiniAppBadge::class`) next to its [MiniApp]; the others bind nothing.
 */
public interface MiniAppBadge {
    /** [MiniApp.id] of the mini-app it belongs to. */
    public val id: String

    /** Not shown while `0`. */
    public val count: Flow<Int>
}
