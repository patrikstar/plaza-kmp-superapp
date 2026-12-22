package io.github.patrikstar.plaza.app.graph

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.auth.domain.Session
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.home.presentation.navigation.HomeRoute
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.SettingsRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class) // runCurrent: step the test scheduler to see the state between read and start.
class SessionAppStartTest {

    private val navigator = Navigator(startRoute = AuthRoute.Intro)

    @Test
    fun aStoredSessionStartsOnHome() = runTest {
        val start = SessionAppStart(StoredAuth(DEMO_SESSION), navigator)

        start.start()

        assertEquals(listOf(HomeRoute.Home), navigator.backStack.value)
        assertTrue(start.isReady.value)
    }

    @Test
    fun noSessionStartsOnTheIntro() = runTest {
        val start = SessionAppStart(StoredAuth(session = null), navigator)

        start.start()

        assertEquals(listOf(AuthRoute.Intro), navigator.backStack.value)
        assertTrue(start.isReady.value)
    }

    @Test
    fun notReadyUntilTheSessionIsRead() = runTest {
        val storage = MutableSharedFlow<Session?>()
        val start = SessionAppStart(StoredAuth(sessionFlow = storage), navigator)

        launch { start.start() }
        runCurrent()
        assertFalse(start.isReady.value)

        storage.emit(DEMO_SESSION)
        runCurrent()
        assertTrue(start.isReady.value)
        assertEquals(listOf(HomeRoute.Home), navigator.backStack.value)
    }

    @Test
    fun aSecondStartKeepsWhereTheUserIs() = runTest {
        val start = SessionAppStart(StoredAuth(DEMO_SESSION), navigator)
        start.start()
        navigator.navigate(SettingsRoute.Settings)

        // A rotated Activity composes the app again.
        start.start()

        assertEquals(listOf(HomeRoute.Home, SettingsRoute.Settings), navigator.backStack.value)
    }
}
