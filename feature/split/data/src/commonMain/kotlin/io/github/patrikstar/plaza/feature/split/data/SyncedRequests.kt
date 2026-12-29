package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.network.CurrentUser
import kotlinx.coroutines.flow.first

/** What the server is asked for at once, unlike the changes in the outbox (ADR-053). */
internal class SyncedRequests(private val sync: SplitSync, private val currentUser: CurrentUser) {
    /**
     * Between two syncs. Before: the server must know the group and the member it is about, and an expense that is sent after I
     * have left would be refused. After: the screens show the answer, also when the server has refused.
     */
    suspend fun <T> send(request: suspend () -> Outcome<T>): Outcome<T> = outcomeOf {
        val userId = checkNotNull(currentUser.id.first()) { "Nobody is signed in" }
        sync.sync(userId).getOrThrow()
        val result = request()
        sync.sync(userId)
        result.getOrThrow()
    }
}
