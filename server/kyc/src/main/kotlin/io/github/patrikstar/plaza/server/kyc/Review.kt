package io.github.patrikstar.plaza.server.kyc

import io.github.patrikstar.plaza.server.common.repeatEvery
import kotlin.time.Duration.Companion.seconds
import org.slf4j.LoggerFactory

/**
 * Stands in for the people and services that check documents. What waits is in the database, so a restart loses nothing,
 * and several servers can do this at once.
 */
internal suspend fun reviewApplications(service: KycService): Nothing =
    repeatEvery(CHECK_PERIOD, logger, "Applications wait for the next try") { service.reviewDue() }

private val CHECK_PERIOD = 1.seconds
private val logger = LoggerFactory.getLogger("io.github.patrikstar.plaza.server.kyc.Review")
