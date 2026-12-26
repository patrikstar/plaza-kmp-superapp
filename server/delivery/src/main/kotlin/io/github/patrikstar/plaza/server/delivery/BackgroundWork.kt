package io.github.patrikstar.plaza.server.delivery

import io.github.patrikstar.plaza.server.common.ParcelListener
import io.github.patrikstar.plaza.server.common.tryNow
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.slf4j.LoggerFactory

/**
 * Plays the couriers. When a parcel moves next is in the database, and so is what [listener] hasn't heard yet: a restart
 * loses nothing, and several servers can do this at once.
 */
internal suspend fun moveParcels(delivery: SimulatedDelivery, listener: ParcelListener) {
    while (true) {
        tryNow(logger, "Parcels wait for the next try") {
            delivery.moveDue()
            delivery.news().forEach { parcel ->
                // One that can't be told about doesn't hold back the others.
                tryNow(logger, "The parcel ${parcel.id} waits to be told about") {
                    listener.onMoved(parcel.id, parcel.status)
                    delivery.told(parcel)
                }
            }
        }
        delay(PERIOD)
    }
}

private val PERIOD = 1.seconds
private val logger = LoggerFactory.getLogger("io.github.patrikstar.plaza.server.delivery.BackgroundWork")
