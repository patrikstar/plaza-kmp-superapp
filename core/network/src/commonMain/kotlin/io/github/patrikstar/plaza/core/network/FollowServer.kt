package io.github.patrikstar.plaza.core.network

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import kotlinx.coroutines.flow.collectLatest

/** Runs [block] while somebody is signed in: cancelled at a sign-out, started again for the next user. Never returns. */
public suspend fun CurrentUser.whileSignedIn(block: suspend (userId: String) -> Unit) {
    id.collectLatest { userId -> if (userId != null) block(userId) }
}

/**
 * Keeps what the app has of the server's data up to date: [refresh] whenever [listen] says that there may be something
 * new. A lost connection is opened again, and then everything missed is fetched. Never returns.
 *
 * @param beforeListening what is fetched once for every connection, and doesn't change while it is open.
 */
public suspend fun followServer(
    listen: suspend (onChange: suspend () -> Unit) -> Unit,
    beforeListening: suspend () -> Outcome<Unit> = { Outcome.Success(Unit) },
    refresh: suspend () -> Outcome<Unit>,
): Nothing = retryingForever { works ->
    // A request first: it renews an expired token, and works where WebSockets are blocked.
    refresh().getOrThrow()
    beforeListening().getOrThrow()
    listen {
        works()
        refresh().getOrThrow()
    }
}
