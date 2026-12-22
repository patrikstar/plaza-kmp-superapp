package io.github.patrikstar.plaza.core.network

import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

/**
 * For work that lives as long as the session: a failure (the database busy, the connection gone) must not end it, and no
 * screen asked for this, so there is nobody to show it to. `null` when [block] failed.
 */
public suspend fun <T> ignoringFailure(block: suspend () -> T): T? = try {
    block()
} catch (_: CancellationException) {
    // A lost WebSocket cancels what was reading it, not this work.
    currentCoroutineContext().ensureActive()
    null
} catch (_: Exception) {
    null
}

/**
 * Runs [block] again whenever it ends or fails, after a pause that doubles from [MIN_RETRY_DELAY] to [MAX_RETRY_DELAY];
 * [block] calls its parameter once it works, and the pause is short again. [onEnd] runs before each pause. Never returns.
 */
public suspend fun retryingForever(onEnd: () -> Unit = {}, block: suspend (works: () -> Unit) -> Unit): Nothing {
    var pause = MIN_RETRY_DELAY
    while (true) {
        ignoringFailure { block { pause = MIN_RETRY_DELAY } }
        onEnd()
        delay(pause)
        pause = minOf(pause * 2, MAX_RETRY_DELAY)
    }
}

public val MIN_RETRY_DELAY: Duration = 1.seconds
public val MAX_RETRY_DELAY: Duration = 15.seconds
