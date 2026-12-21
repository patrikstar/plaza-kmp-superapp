package io.github.patrikstar.plaza.feature.chat.data

import kotlin.coroutines.cancellation.CancellationException

/**
 * For the loops that live as long as the app: a failure (the database busy) must not end them, and no screen asked for
 * this, so there is nobody to show it to. `null` when [block] failed.
 */
internal suspend fun <T> ignoringFailure(block: suspend () -> T): T? = try {
    block()
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (_: Exception) {
    null
}
