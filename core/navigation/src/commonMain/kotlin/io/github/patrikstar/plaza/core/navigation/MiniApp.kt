package io.github.patrikstar.plaza.core.navigation

/**
 * A mini-app on the main screen (ADR-022, ADR-041). Each mini-app binds one in Koin (`bind MiniApp::class`); the main
 * screen lists them all, ordered by [order]. A platform feature (auth, settings) has none.
 *
 * Only what every UI needs: the title and the icon are UI resources, looked up by [id] in each UI toolkit.
 */
public interface MiniApp {
    /** Stable: the key of its title and icon in each UI, later of deep links. Never renamed once released. */
    public val id: String

    /** Opened on top of the main screen. */
    public val entryRoute: Route

    /** Position among the mini-apps, ascending. Gaps are fine, so a new mini-app can go between two others. */
    public val order: Int
}
