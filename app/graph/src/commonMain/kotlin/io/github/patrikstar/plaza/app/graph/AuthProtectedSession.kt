package io.github.patrikstar.plaza.app.graph

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.applock.domain.ProtectedSession
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Auth's session, as the app lock sees it (ADR-042). */
internal class AuthProtectedSession(
    private val auth: AuthRepository,
    private val navigator: Navigator,
) : ProtectedSession {

    override val isActive: Flow<Boolean> = auth.session.map { it != null && !it.isDemo }

    override suspend fun end() {
        auth.endSession()
        // [SessionWatch] does the same, but maybe later: the lock must not open on the screens of the ended session.
        navigator.replaceAll(listOf(AuthRoute.Intro))
    }
}
