package io.github.patrikstar.plaza.feature.split.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.Route

/** Split among the mini-apps (ADR-022). [ID] is also the key of its appearance in `splitMiniAppAppearance`. */
public object SplitMiniApp : MiniApp {
    public const val ID: String = "split"

    override val id: String = ID
    override val entryRoute: Route = SplitRoute.Groups
    override val order: Int = 10
}
