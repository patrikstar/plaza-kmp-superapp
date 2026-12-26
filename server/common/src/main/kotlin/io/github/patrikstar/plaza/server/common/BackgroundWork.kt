package io.github.patrikstar.plaza.server.common

import kotlin.coroutines.cancellation.CancellationException
import org.slf4j.Logger

/** For work that comes round again: what fails now is written to the log as [failure], and has its next turn. */
suspend fun tryNow(logger: Logger, failure: String, block: suspend () -> Unit) = try {
    block()
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (exception: Exception) {
    logger.warn(failure, exception)
}
