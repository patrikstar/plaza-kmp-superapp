package io.github.patrikstar.plaza.app.graph

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.auth.api.Session
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.CodePurpose
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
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
    private val profile = CheckedProfile()
    private val navigator = Navigator(startRoute = AuthRoute.Intro)

    private fun TestScope.startWatch() {
        backgroundScope.launch { SessionWatch(auth, profile, navigator).run() }
        runCurrent()
    }

    @Test
    fun theEndOfASessionOpensTheIntroFromAnyScreen() = runTest {
        session.value = DEMO_SESSION
        startWatch()
        navigator.replaceAll(listOf(BankingRoute.Overview, SettingsRoute.Settings))

        session.value = null
        runCurrent()

        assertEquals(listOf(AuthRoute.Intro), navigator.backStack.value)
    }

    @Test
    fun beingSignedOutAtTheStartChangesNothing() = runTest {
        navigator.navigate(AuthRoute.VerifyCode("challenge-1", CodePurpose.SignIn))

        startWatch()

        assertEquals(
            listOf(AuthRoute.Intro, AuthRoute.VerifyCode("challenge-1", CodePurpose.SignIn)),
            navigator.backStack.value,
        )
        assertEquals(0, profile.refreshes)
    }

    @Test
    fun aStoredSessionIsCheckedWithTheServerOnce() = runTest {
        session.value = DEMO_SESSION
        startWatch()

        session.value = DEMO_SESSION.copy(name = "New name")
        runCurrent()

        assertEquals(1, profile.refreshes)
    }
}
