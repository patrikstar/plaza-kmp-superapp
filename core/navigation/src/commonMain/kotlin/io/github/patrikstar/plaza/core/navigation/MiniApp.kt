package io.github.patrikstar.plaza.core.navigation

/**
 * A mini-app on Home (ADR-004, ADR-022). Each mini-app binds one in Koin (`bind MiniApp::class`); Home lists them
 * all, ordered by [order]. A platform feature (auth, settings) has none.
 *
 * Only what every UI needs: the title and the icon are UI resources, looked up by [id] in each UI toolkit.
 */
public interface MiniApp {
    /** Stable: the key of the tile's title and icon in each UI, later of deep links. Never renamed once released. */
    public val id: String

    /** Opened on top of Home when the tile is tapped. */
    public val entryRoute: Route

    /** Position on Home, ascending. Gaps are fine, so a new mini-app can go between two others. */
    public val order: Int
}
