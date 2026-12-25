package io.github.patrikstar.plaza.app.graph

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.profile.domain.ProfileRepository
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.map

/**
 * Follows the session while the app runs (ADR-034). When it ends, by a sign-out or by the server, whatever is open gives
 * way to the intro, and Back never returns there. The first screen of the app is [SessionAppStart]'s.
 */
internal class SessionWatch(
    private val auth: AuthRepository,
    private val profile: ProfileRepository,
    private val navigator: Navigator,
) {
    /** Never returns. */
    suspend fun run() {
        auth.session
            .map { it != null }
            .distinctUntilChanged()
            .dropWhile { isSignedIn -> !isSignedIn }
            .collectLatest { isSignedIn ->
                if (isSignedIn) {
                    // Finds out about a session that ended while the app was closed. Offline it stays as it is.
                    profile.refresh()
                } else {
                    navigator.replaceAll(listOf(AuthRoute.Intro))
                }
            }
    }
}
