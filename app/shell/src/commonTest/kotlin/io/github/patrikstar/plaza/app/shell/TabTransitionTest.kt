package io.github.patrikstar.plaza.app.shell

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import io.github.patrikstar.plaza.core.navigation.Route
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TabTransitionTest {

    private val home = FakeScene(HomeRoute, tabMetadata)
    private val chat = FakeScene(ChatRoute, tabMetadata)
    private val intro = FakeScene(IntroRoute)

    @Test
    fun nothingMovesBetweenTabs() {
        val transition = assertNotNull(tabTransition(home, chat))

        assertEquals(EnterTransition.None, transition.targetContentEnter)
        assertEquals(ExitTransition.None, transition.initialContentExit)
    }

    @Test
    fun otherScreensKeepTheDefault() {
        assertNull(tabTransition(intro, home))
        assertNull(tabTransition(home, intro))
    }

    private data object HomeRoute : Route

    private data object ChatRoute : Route

    private data object IntroRoute : Route

    private class FakeScene(route: Route, metadata: Map<String, Any> = emptyMap()) : Scene<Route> {
        override val key: Any = route
        override val entries = listOf(NavEntry(route, metadata = metadata) {})
        override val previousEntries = emptyList<NavEntry<Route>>()
        override val content: @Composable () -> Unit = {}
    }
}
