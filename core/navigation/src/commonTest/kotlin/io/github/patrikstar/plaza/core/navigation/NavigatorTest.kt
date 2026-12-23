package io.github.patrikstar.plaza.core.navigation

import app.cash.turbine.test
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class NavigatorTest {

    private data object Home : Route
    private data class Details(val id: String) : Route
    private data class Sheet(val id: String) : ModalRoute

    @Test
    fun startsWithStartRoute() {
        val navigator = Navigator(Home)

        assertEquals(listOf(Home), navigator.backStack.value)
        assertEquals(Home, navigator.current)
    }

    @Test
    fun navigatePushesRoute() {
        val navigator = Navigator(Home)

        navigator.navigate(Details("a"))

        assertEquals(listOf(Home, Details("a")), navigator.backStack.value)
    }

    @Test
    fun navigateToCurrentTopIsIgnored() {
        val navigator = Navigator(Home)

        navigator.navigate(Details("a"))
        navigator.navigate(Details("a"))

        assertEquals(listOf(Home, Details("a")), navigator.backStack.value)
    }

    @Test
    fun navigatingToRouteDeeperInStackPopsBackToIt() {
        val navigator = Navigator(Home)
        navigator.navigate(Details("a"))
        navigator.navigate(Details("b"))

        navigator.navigate(Details("a"))

        assertEquals(listOf(Home, Details("a")), navigator.backStack.value)
    }

    @Test
    fun navigatingToStartRoutePopsToRoot() {
        val navigator = Navigator(Home)
        navigator.navigate(Details("a"))

        navigator.navigate(Home)

        assertEquals(listOf(Home), navigator.backStack.value)
    }

    @Test
    fun navigateToSameScreenWithOtherPayloadPushes() {
        val navigator = Navigator(Home)

        navigator.navigate(Details("a"))
        navigator.navigate(Details("b"))

        assertEquals(listOf(Home, Details("a"), Details("b")), navigator.backStack.value)
    }

    @Test
    fun aTabOpensOverTheFirstScreenAndReplacesAnotherTab() {
        val navigator = Navigator(Home)

        navigator.selectTab(Details("chat"))
        navigator.navigate(Details("inside"))
        navigator.selectTab(Details("settings"))
        assertEquals(listOf(Home, Details("settings")), navigator.backStack.value)

        navigator.back()
        assertEquals(listOf<Route>(Home), navigator.backStack.value)
    }

    @Test
    fun theFirstTabIsTheFirstScreen() {
        val navigator = Navigator(Home)
        navigator.selectTab(Details("chat"))

        navigator.selectTab(Home)

        assertEquals(listOf<Route>(Home), navigator.backStack.value)
    }

    @Test
    fun backPopsTop() {
        val navigator = Navigator(Home)
        navigator.navigate(Details("a"))

        assertTrue(navigator.back())
        assertEquals(listOf(Home), navigator.backStack.value)
    }

    @Test
    fun replaceCurrentKeepsWhatIsBelow() {
        val navigator = Navigator(Home)
        navigator.navigate(Details("a"))

        navigator.replaceCurrent(Details("b"))

        assertEquals(listOf(Home, Details("b")), navigator.backStack.value)
    }

    @Test
    fun backAtRootDoesNothing() {
        val navigator = Navigator(Home)

        assertFalse(navigator.back())
        assertEquals(listOf(Home), navigator.backStack.value)
    }

    @Test
    fun replaceAllSetsNewStack() {
        val navigator = Navigator(Home)
        navigator.navigate(Details("a"))

        navigator.replaceAll(listOf(Details("root"), Details("b")))

        assertEquals(listOf(Details("root"), Details("b")), navigator.backStack.value)
    }

    @Test
    fun replaceAllRejectsEmptyStack() {
        assertFailsWith<IllegalArgumentException> { Navigator(Home).replaceAll(emptyList()) }
    }

    @Test
    fun syncAcceptsPlatformStack() {
        val navigator = Navigator(Home)
        navigator.navigate(Details("a"))
        navigator.navigate(Details("b"))

        navigator.sync(listOf(Home, Details("a"))) // SwiftUI swipe-back popped one screen

        assertEquals(listOf(Home, Details("a")), navigator.backStack.value)
    }

    @Test
    fun syncIgnoresEmptyStack() {
        val navigator = Navigator(Home)

        navigator.sync(emptyList())

        assertEquals(listOf(Home), navigator.backStack.value)
    }

    @Test
    fun equalStackIsNotReEmitted() = runTest {
        val navigator = Navigator(Home)
        navigator.navigate(Details("a"))

        navigator.backStack.test {
            assertEquals(listOf(Home, Details("a")), awaitItem())
            // SwiftUI reports the stack it just received back: must not trigger another render pass.
            navigator.sync(listOf(Home, Details("a")))
            expectNoEvents()
        }
    }

    @Test
    fun modalRoutesAreOrdinaryStackEntries() {
        val navigator = Navigator(Home)
        navigator.navigate(Details("a"))

        navigator.navigate(Sheet("a"))
        navigator.navigate(Sheet("b"))
        assertEquals(listOf(Home, Details("a"), Sheet("a"), Sheet("b")), navigator.backStack.value)

        assertTrue(navigator.back())
        assertTrue(navigator.back())
        assertEquals(listOf(Home, Details("a")), navigator.backStack.value)
    }
}
