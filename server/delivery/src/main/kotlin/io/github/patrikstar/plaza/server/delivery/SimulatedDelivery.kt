package io.github.patrikstar.plaza.server.delivery

import io.github.patrikstar.plaza.server.common.DeliveryService
import io.github.patrikstar.plaza.server.common.Locker
import io.github.patrikstar.plaza.server.common.Parcel
import io.github.patrikstar.plaza.server.common.ParcelStatus
import java.time.Clock
import java.util.UUID
import java.util.random.RandomGenerator
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

/**
 * A delivery service without couriers (ADR-051): once a parcel is handed in it moves by itself, as fast as [config] says.
 * It believes the sender: a real locker would notice that nothing was put into it.
 */
internal class SimulatedDelivery(
    private val store: DeliveryStore,
    private val config: DeliveryConfig,
    private val clock: Clock,
    private val random: RandomGenerator,
) : DeliveryService {

    override suspend fun lockers(text: String): List<Locker> {
        val words = text.lowercase().split(' ', ',').filter(String::isNotEmpty)
        return store.transaction { lockers(words, MAX_LOCKERS) }
    }

    override fun hasLocker(id: String): Boolean = DeliveryRecords.hasLocker(id)

    override fun announce(id: UUID, lockerId: String): Boolean {
        if (!hasLocker(lockerId)) return false
        val number = buildString { repeat(NUMBER_LENGTH) { append(random.nextInt(10)) } }
        DeliveryRecords.add(ParcelRecord(id, number, lockerId, ParcelStatus.Announced))
        return true
    }

    override fun handIn(id: UUID): Boolean {
        val parcel = DeliveryRecords.lock(id)?.takeIf { it.status == ParcelStatus.Announced } ?: return false
        DeliveryRecords.update(
            parcel.copy(status = ParcelStatus.Accepted, acceptedAt = clock.millis(), movesAt = after(config.stepTime)),
        )
        return true
    }

    override fun collect(id: UUID): Boolean {
        val parcel = DeliveryRecords.lock(id)?.takeIf { it.status == ParcelStatus.Ready } ?: return false
        DeliveryRecords.update(
            parcel.copy(status = ParcelStatus.Collected, collectedAt = clock.millis(), movesAt = null),
        )
        return true
    }

    override fun cancel(id: UUID) {
        val parcel = DeliveryRecords.lock(id)?.takeIf { it.status == ParcelStatus.Announced } ?: return
        DeliveryRecords.update(parcel.copy(status = ParcelStatus.Cancelled))
    }

    override fun parcels(ids: List<UUID>): Map<UUID, Parcel> = DeliveryRecords.parcels(ids)

    /** Every parcel whose time has come goes one step further. */
    suspend fun moveDue() {
        store.transaction { due(clock.millis()) }.forEach { id ->
            store.transaction {
                // Another server, or the receiver, may have been faster.
                val parcel = lock(id)?.takeIf { it.movesAt != null && it.movesAt <= clock.millis() }
                parcel?.let(::moved)?.let { update(it.copy(isToldAbout = false)) }
            }
        }
    }

    /** Those that moved by themselves, and whose sender hasn't heard of it. */
    suspend fun news(): List<ParcelRecord> = store.transaction { news(NEWS_AT_ONCE) }

    /** It may have moved again meanwhile: then there is still something to tell. */
    suspend fun told(parcel: ParcelRecord) = store.transaction { setToldAbout(parcel.id, parcel.status) }

    private fun moved(parcel: ParcelRecord): ParcelRecord? = when (parcel.status) {
        ParcelStatus.Accepted -> parcel.copy(
            status = ParcelStatus.InTransit,
            sentAt = clock.millis(),
            movesAt = after(config.stepTime),
        )
        ParcelStatus.InTransit -> parcel.copy(
            status = ParcelStatus.Ready,
            readyAt = clock.millis(),
            movesAt = after(TIME_TO_COLLECT),
        )
        ParcelStatus.Ready -> parcel.copy(status = ParcelStatus.Returned, movesAt = null)
        ParcelStatus.Announced, ParcelStatus.Collected, ParcelStatus.Returned, ParcelStatus.Cancelled -> null
    }

    private fun after(time: Duration): Long = clock.millis() + time.inWholeMilliseconds

    private companion object {
        /** Not faster in the simulation: people need their time. */
        val TIME_TO_COLLECT = 3.days
        const val NUMBER_LENGTH = 12
        const val MAX_LOCKERS = 50
        const val NEWS_AT_ONCE = 100
    }
}
