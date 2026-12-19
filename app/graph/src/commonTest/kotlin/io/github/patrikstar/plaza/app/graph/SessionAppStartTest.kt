package io.github.patrikstar.plaza.app.graph

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.domain.ChallengeId
import io.github.patrikstar.plaza.feature.auth.domain.CodeChallenge
import io.github.patrikstar.plaza.feature.auth.domain.DemoAccount
import io.github.patrikstar.plaza.feature.auth.domain.Session
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.home.presentation.navigation.HomeRoute
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.SettingsRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class) // runCurrent: step the test scheduler to see the state between read and start.
class SessionAppStartTest {

    private val navigator = Navigator(startRoute = AuthRoute.SignIn)

    @Test
    fun aStoredSessionStartsOnHome() = runTest {
        val start = SessionAppStart(StoredAuth(Session("demo@plaza.dev")), navigator)

        start.start()

        assertEquals(listOf(HomeRoute.Home), navigator.backStack.value)
        assertTrue(start.isReady.value)
    }

    @Test
    fun noSessionStartsOnSignIn() = runTest {
        val start = SessionAppStart(StoredAuth(session = null), navigator)

        start.start()

        assertEquals(listOf(AuthRoute.SignIn), navigator.backStack.value)
        assertTrue(start.isReady.value)
    }

    @Test
    fun notReadyUntilTheSessionIsRead() = runTest {
        val storage = MutableSharedFlow<Session?>()
        val start = SessionAppStart(StoredAuth(sessionFlow = storage), navigator)

        launch { start.start() }
        runCurrent()
        assertFalse(start.isReady.value)

        storage.emit(Session("demo@plaza.dev"))
        runCurrent()
        assertTrue(start.isReady.value)
        assertEquals(listOf(HomeRoute.Home), navigator.backStack.value)
    }

    @Test
    fun aSecondStartKeepsWhereTheUserIs() = runTest {
        val start = SessionAppStart(StoredAuth(Session("demo@plaza.dev")), navigator)
        start.start()
        navigator.navigate(SettingsRoute.Settings)

        // A rotated Activity composes the app again.
        start.start()

        assertEquals(listOf(HomeRoute.Home, SettingsRoute.Settings), navigator.backStack.value)
    }

    /** Only [session] matters to the start; the rest is never called. */
    private class StoredAuth(
        session: Session? = null,
        private val sessionFlow: Flow<Session?> = MutableStateFlow(session),
    ) : AuthRepository {
        override val session: Flow<Session?> get() = sessionFlow
        override val demoAccount: DemoAccount? = null

        override suspend fun signIn(email: String, password: String): Outcome<ChallengeId> = error("unused")

        override fun observeChallenge(id: ChallengeId): Flow<CodeChallenge?> = error("unused")

        override suspend fun verifyCode(id: ChallengeId, code: String): Outcome<Unit> = error("unused")

        override suspend fun resendCode(id: ChallengeId): Outcome<Unit> = error("unused")

        override suspend fun signOut(): Unit = error("unused")
    }
}
