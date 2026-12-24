package io.github.patrikstar.plaza.server.transfers

import io.github.patrikstar.plaza.server.common.PersonTransferListener
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.slf4j.LoggerFactory

/**
 * The other banks' side of payments that leave Plaza: settles each one when its time has come. What is due is in the
 * database, so a restart loses nothing, and several servers can do this at once.
 */
internal suspend fun settlePayments(payments: PaymentsService) {
    while (true) {
        tryNow("Payments wait for the next try") { payments.settleDue() }
        delay(SETTLEMENT_PERIOD)
    }
}

/**
 * Tells [listener] about new person transfers. An event is deleted once it was heard: one that wasn't is told again, so
 * the listener may hear of a transfer twice, but never misses one.
 */
internal suspend fun deliverEvents(store: TransfersStore, news: EventNews, listener: PersonTransferListener) {
    while (true) {
        tryNow("Transfers wait to be told about") {
            store.transaction { events(EVENTS_AT_ONCE) }.forEach { event ->
                // One that can't be delivered doesn't hold back the others.
                tryNow("The transfer ${event.transferId} waits to be told about") {
                    listener.onPersonTransfer(event.transferId, event.authorId, event.otherId)
                    store.transaction { deleteEvent(event.transferId) }
                }
            }
        }
        news.await(EVENT_PERIOD)
    }
}

private suspend fun tryNow(failure: String, block: suspend () -> Unit) = try {
    block()
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (exception: Exception) {
    logger.warn(failure, exception)
}

private val SETTLEMENT_PERIOD = 1.seconds

/** For what failed, and for what another server has written. */
private val EVENT_PERIOD = 5.seconds
private const val EVENTS_AT_ONCE = 100
private val logger = LoggerFactory.getLogger("io.github.patrikstar.plaza.server.transfers.BackgroundWork")
