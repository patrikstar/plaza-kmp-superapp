package io.github.patrikstar.plaza.server.banking

import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.slf4j.LoggerFactory

/**
 * The other banks' side of payments that leave Plaza: settles each one when its time has come. What is due is in the
 * database, so a restart loses nothing, and several servers can do this at once.
 */
internal suspend fun settlePayments(service: BankingService) {
    while (true) {
        try {
            service.settleDue()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            logger.warn("Payments wait for the next try", exception)
        }
        delay(CHECK_PERIOD)
    }
}

private val CHECK_PERIOD = 1.seconds
private val logger = LoggerFactory.getLogger("io.github.patrikstar.plaza.server.banking.Settlement")
