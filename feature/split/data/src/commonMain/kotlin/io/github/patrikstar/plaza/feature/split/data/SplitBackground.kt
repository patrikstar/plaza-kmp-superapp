package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.followServer
import io.github.patrikstar.plaza.core.network.retryingForever
import io.github.patrikstar.plaza.core.network.whileSignedIn
import io.github.patrikstar.plaza.feature.split.database.SplitDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Syncs the groups while somebody is signed in, without a screen (ADR-053): when the server says that something has
 * changed, and as soon as there is something to send.
 */
internal class SplitBackground(
    private val currentUser: CurrentUser,
    private val dao: SplitDao,
    private val server: SplitServer,
    private val sync: SplitSync,
) {
    fun start(scope: CoroutineScope) {
        scope.launch {
            currentUser.whileSignedIn { userId ->
                try {
                    coroutineScope {
                        launch { followServer(server::listen) { sync.sync(userId) } }
                        launch { sendChanges(userId) }
                    }
                } finally {
                    sync.reset()
                }
            }
        }
    }

    private suspend fun sendChanges(userId: String): Nothing = retryingForever { works ->
        while (true) {
            dao.observeOutboxSize().first { it > 0 }
            sync.sync(userId).getOrThrow()
            works()
        }
    }
}
