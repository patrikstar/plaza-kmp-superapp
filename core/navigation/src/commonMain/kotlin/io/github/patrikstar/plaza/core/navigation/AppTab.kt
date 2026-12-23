package io.github.patrikstar.plaza.core.navigation

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * A tab of the bar at the bottom (ADR-045). A feature with one binds it in Koin (`bind AppTab::class`); the shell lists
 * them all by [order]. The first one is the root of the signed-in app, the others open over it.
 *
 * Only what every UI needs: the title and the icon are UI resources, looked up by [id] in each UI toolkit.
 */
public interface AppTab {
    /** Stable, like [MiniApp.id]. */
    public val id: String

    /** The only screen of the tab with the bar; whatever it opens covers the bar. */
    public val route: Route

    /** Position in the bar, ascending. */
    public val order: Int

    /** A number on the icon, such as Chat's unread messages. Not shown while `0`. */
    public val count: Flow<Int> get() = flowOf(0)
}
