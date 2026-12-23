package io.github.patrikstar.plaza.app.graph

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.applock.domain.ActionMark
import io.github.patrikstar.plaza.feature.applock.domain.AppLock
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.domain.Session
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.SettingsRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class) // runCurrent: step the test scheduler to see the state between read and start.
class SessionAppStartTest {

    private val navigator = Navigator(startRoute = AuthRoute.Intro)

    private val lockFile = FakeLockFile()

    private fun TestScope.appStart(auth: AuthRepository) = SessionAppStart(
        auth,
        AppLock(lockFile, AuthProtectedSession(auth, navigator), FakeClock, backgroundScope),
        navigator,
    )

    /** ADR-042: without a PIN, a session nobody has used for too long doesn't open again. */
    @Test
    fun anUnusedSessionStartsOnTheIntro() = runTest {
        lockFile.mark = ActionMark(FakeClock.uptime() - 11.minutes, FakeClock.now() - 11.minutes)
        val start = appStart(StoredAuth(DEMO_SESSION))

        start.start()

        assertEquals(listOf(AuthRoute.Intro), navigator.backStack.value)
        assertTrue(start.isReady.value)
    }

    @Test
    fun aStoredSessionStartsOnBanking() = runTest {
        val start = appStart(StoredAuth(DEMO_SESSION))

        start.start()

        assertEquals(listOf(BankingRoute.Overview), navigator.backStack.value)
        assertTrue(start.isReady.value)
    }

    @Test
    fun noSessionStartsOnTheIntro() = runTest {
        val start = appStart(StoredAuth(session = null))

        start.start()

        assertEquals(listOf(AuthRoute.Intro), navigator.backStack.value)
        assertTrue(start.isReady.value)
    }

    @Test
    fun notReadyUntilTheSessionIsRead() = runTest {
        val storage = MutableSharedFlow<Session?>(replay = 1)
        val start = appStart(StoredAuth(sessionFlow = storage))

        launch { start.start() }
        runCurrent()
        assertFalse(start.isReady.value)

        storage.emit(DEMO_SESSION)
        runCurrent()
        assertTrue(start.isReady.value)
        assertEquals(listOf(BankingRoute.Overview), navigator.backStack.value)
    }

    @Test
    fun aSecondStartKeepsWhereTheUserIs() = runTest {
        val start = appStart(StoredAuth(DEMO_SESSION))
        start.start()
        navigator.navigate(SettingsRoute.Settings)

        // A rotated Activity composes the app again.
        start.start()

        assertEquals(listOf(BankingRoute.Overview, SettingsRoute.Settings), navigator.backStack.value)
    }
}
