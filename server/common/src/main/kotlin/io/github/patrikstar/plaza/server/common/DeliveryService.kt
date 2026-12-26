package io.github.patrikstar.plaza.server.common

import java.util.UUID

/**
 * Carries parcels from one locker to another (ADR-051). `server:delivery` implements it and only pretends to; a real
 * carrier would take its place behind this interface.
 *
 * Whatever isn't `suspend` works inside the caller's transaction: a parcel and what it belongs to change together.
 */
interface DeliveryService {
    /** Those with every word of [text] in the city or the address, in the order of cities; all of them for an empty one. */
    suspend fun lockers(text: String): List<Locker>

    fun hasLocker(id: String): Boolean

    /** A parcel [id] will come to the locker [lockerId]. `false` if there is no such locker. */
    fun announce(id: UUID, lockerId: String): Boolean

    /** The sender puts it into any locker. `false` if it isn't waited for. */
    fun handIn(id: UUID): Boolean

    /** Opens the locker for the receiver. `false` if the parcel isn't in it. */
    fun collect(id: UUID): Boolean

    /** Nobody will hand it in. Changes nothing once it is on its way. */
    fun cancel(id: UUID)

    fun parcels(ids: List<UUID>): Map<UUID, Parcel>
}

/** @property id printed on it, too. */
class Locker(val id: String, val city: String, val address: String)

/**
 * @property number for the people, unlike its id.
 * @property acceptedAt epoch milliseconds, like the other times; `null` until then.
 * @property collectBy when it goes back to the sender; only while it waits in the locker.
 */
class Parcel(
    val number: String,
    val status: ParcelStatus,
    val locker: Locker,
    val acceptedAt: Long?,
    val sentAt: Long?,
    val readyAt: Long?,
    val collectedAt: Long?,
    val collectBy: Long?,
)

/** In the order they happen. [key] is stored. */
enum class ParcelStatus(val key: String) {
    Announced("announced"),
    Accepted("accepted"),
    InTransit("in_transit"),

    /** In the locker of the receiver. */
    Ready("ready"),
    Collected("collected"),

    /** Nobody collected it in time. */
    Returned("returned"),

    /** Nobody will hand it in. */
    Cancelled("cancelled"),
}

/** Whoever sends parcels; `server:marketplace` implements it. */
fun interface ParcelListener {
    /**
     * The parcel [id] has moved by itself to [status]. Steps may be left out, and one may be told twice: what counts is
     * where it is now.
     */
    suspend fun onMoved(id: UUID, status: ParcelStatus)
}
