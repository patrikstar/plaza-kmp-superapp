package io.github.patrikstar.plaza.feature.tickets.data

import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.whileSignedIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Keeps my tickets as the server has them while somebody is signed in, without a screen: they have to open offline. */
internal class TicketsBackground(
    private val currentUser: CurrentUser,
    private val repository: ServerTicketsRepository,
) {
    fun start(scope: CoroutineScope) {
        scope.launch { currentUser.whileSignedIn { repository.run() } }
    }
}
