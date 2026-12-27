package io.github.patrikstar.plaza.server.common

import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlinx.coroutines.delay
import org.slf4j.Logger

/** For work that comes round again: what fails now is written to the log as [failure], and has its next turn. */
suspend fun tryNow(logger: Logger, failure: String, block: suspend () -> Unit) = try {
    block()
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (exception: Exception) {
    logger.warn(failure, exception)
}

/** Does [block] by [tryNow] now and then again after every [period]. Never returns. */
suspend fun repeatEvery(period: Duration, logger: Logger, failure: String, block: suspend () -> Unit): Nothing {
    while (true) {
        tryNow(logger, failure, block)
        delay(period)
    }
}
