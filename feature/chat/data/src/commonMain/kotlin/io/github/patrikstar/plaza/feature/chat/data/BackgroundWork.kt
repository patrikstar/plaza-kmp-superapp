package io.github.patrikstar.plaza.feature.chat.data

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * For the loops that live as long as the session: a failure (the database busy, the connection gone) must not end them,
 * and no screen asked for this, so there is nobody to show it to. `null` when [block] failed.
 */
internal suspend fun <T> ignoringFailure(block: suspend () -> T): T? = try {
    block()
} catch (_: CancellationException) {
    // A lost WebSocket cancels what was reading it, not this loop.
    currentCoroutineContext().ensureActive()
    null
} catch (_: Exception) {
    null
}
