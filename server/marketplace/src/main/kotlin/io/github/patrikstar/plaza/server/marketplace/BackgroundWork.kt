package io.github.patrikstar.plaza.server.marketplace

import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.slf4j.LoggerFactory

/** Those of somebody who began a listing and never published it. */
internal suspend fun deleteUnusedPhotos(photos: PhotosService) {
    while (true) {
        tryNow("Unused photos wait for the next try") { photos.deleteUnused() }
        delay(CLEANING_PERIOD)
    }
}

/**
 * Ends the orders nobody cared for, so no money is held forever. What is due is in the database: a restart loses nothing,
 * and several servers can do this at once.
 */
internal suspend fun endOverdueOrders(orders: OrdersService) {
    while (true) {
        var due = emptyList<UUID>()
        tryNow("Overdue orders wait for the next try") { due = orders.due() }
        // One that fails doesn't hold back the others.
        due.forEach { id -> tryNow("The order $id waits for the next try") { orders.endOverdue(id) } }
        delay(DEADLINE_PERIOD)
    }
}

private suspend fun tryNow(failure: String, block: suspend () -> Unit) = try {
    block()
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (exception: Exception) {
    logger.warn(failure, exception)
}

private val CLEANING_PERIOD = 1.hours
private val DEADLINE_PERIOD = 5.seconds
private val logger = LoggerFactory.getLogger("io.github.patrikstar.plaza.server.marketplace.BackgroundWork")
