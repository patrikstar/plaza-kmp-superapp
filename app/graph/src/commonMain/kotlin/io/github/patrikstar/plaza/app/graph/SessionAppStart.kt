package io.github.patrikstar.plaza.app.graph

import io.github.patrikstar.plaza.core.navigation.AppStart
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/**
 * Signed in on this device: Banking, the main screen (ADR-041); otherwise the intro (ADR-028). Only the stored session is read, nothing else, so
 * the splash screen lasts as little as possible.
 *
 * Decides once per process: the [Navigator] lives as long as the process, so a second [start] (a rotated Activity)
 * must not reset a back stack the user has moved on. Lock-free (ADR-024): the first call to finish wins.
 */
internal class SessionAppStart(
    private val auth: AuthRepository,
    private val navigator: Navigator,
) : AppStart {

    private val claimed = MutableStateFlow(false)
    private val ready = MutableStateFlow(false)

    override val isReady: StateFlow<Boolean> = ready.asStateFlow()

    override suspend fun start() {
        if (ready.value) return
        val signedIn = auth.session.first() != null
        if (!claimed.compareAndSet(expect = false, update = true)) return
        navigator.replaceAll(listOf(if (signedIn) BankingRoute.Overview else AuthRoute.Intro))
        // After the back stack: the first frame drawn is already the right screen.
        ready.value = true
    }
}
