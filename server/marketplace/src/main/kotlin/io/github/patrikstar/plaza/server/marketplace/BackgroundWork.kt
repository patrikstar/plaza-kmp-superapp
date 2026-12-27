package io.github.patrikstar.plaza.server.marketplace

import io.github.patrikstar.plaza.server.common.repeatEvery
import io.github.patrikstar.plaza.server.common.tryNow
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import org.slf4j.LoggerFactory

/** Those of somebody who began a listing and never published it. */
internal suspend fun deleteUnusedPhotos(photos: PhotosService): Nothing =
    repeatEvery(CLEANING_PERIOD, logger, "Unused photos wait for the next try") { photos.deleteUnused() }

/**
 * Ends the orders nobody cared for, so no money is held forever. What is due is in the database: a restart loses nothing,
 * and several servers can do this at once.
 */
internal suspend fun endOverdueOrders(orders: OrdersService): Nothing =
    repeatEvery(DEADLINE_PERIOD, logger, "Overdue orders wait for the next try") {
        orders.due().forEach { id ->
            // One that fails doesn't hold back the others.
            tryNow(logger, "The order $id waits for the next try") { orders.endOverdue(id) }
        }
    }

private val CLEANING_PERIOD = 1.hours
private val DEADLINE_PERIOD = 5.seconds
private val logger = LoggerFactory.getLogger("io.github.patrikstar.plaza.server.marketplace.BackgroundWork")
