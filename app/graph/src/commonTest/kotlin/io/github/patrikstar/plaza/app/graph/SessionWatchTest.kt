package io.github.patrikstar.plaza.app.graph

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.auth.domain.Session
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.home.presentation.navigation.HomeRoute
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.SettingsRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class SessionWatchTest {

    private val session = MutableStateFlow<Session?>(null)
    private val auth = StoredAuth(sessionFlow = session)
    private val navigator = Navigator(startRoute = AuthRoute.SignIn)

    private fun TestScope.startWatch() {
        backgroundScope.launch { SessionWatch(auth, navigator).run() }
        runCurrent()
    }

    @Test
    fun theEndOfASessionOpensSignInFromAnyScreen() = runTest {
        session.value = DEMO_SESSION
        startWatch()
        navigator.replaceAll(listOf(HomeRoute.Home, SettingsRoute.Settings))

        session.value = null
        runCurrent()

        assertEquals(listOf(AuthRoute.SignIn), navigator.backStack.value)
    }

    @Test
    fun beingSignedOutAtTheStartChangesNothing() = runTest {
        navigator.navigate(AuthRoute.VerifyCode("challenge-1"))

        startWatch()

        assertEquals(listOf(AuthRoute.SignIn, AuthRoute.VerifyCode("challenge-1")), navigator.backStack.value)
        assertEquals(0, auth.profileRefreshes)
    }

    @Test
    fun aStoredSessionIsCheckedWithTheServerOnce() = runTest {
        session.value = DEMO_SESSION
        startWatch()

        session.value = DEMO_SESSION.copy(name = "New name")
        runCurrent()

        assertEquals(1, auth.profileRefreshes)
    }
}
