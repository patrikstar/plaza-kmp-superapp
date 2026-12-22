package io.github.patrikstar.plaza.server.kyc

import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.slf4j.LoggerFactory

/**
 * Stands in for the people and services that check documents. What waits is in the database, so a restart loses nothing,
 * and several servers can do this at once.
 */
internal suspend fun reviewApplications(service: KycService) {
    while (true) {
        try {
            service.reviewDue()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            logger.warn("Applications wait for the next try", exception)
        }
        delay(CHECK_PERIOD)
    }
}

private val CHECK_PERIOD = 1.seconds
private val logger = LoggerFactory.getLogger("io.github.patrikstar.plaza.server.kyc.Review")
