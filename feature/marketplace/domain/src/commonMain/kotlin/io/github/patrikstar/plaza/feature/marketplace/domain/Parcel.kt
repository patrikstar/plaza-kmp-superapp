package io.github.patrikstar.plaza.feature.marketplace.domain

import kotlin.jvm.JvmInline
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

/** Printed on the locker. */
@JvmInline
public value class LockerId(public val value: String)

/** Where a purchase can be sent (ADR-051). */
public data class Locker(val id: LockerId, val city: String, val address: String)

/** In the order they happen. */
public enum class ParcelStatus {
    /** The seller has to put it into a locker. */
    Announced,
    Accepted,
    InTransit,

    /** In the buyer's locker. */
    Ready,
    Collected,

    /** Nobody collected it, and it went back to the seller. */
    Returned,

    /** The order was over before it was sent. */
    Cancelled,
}

/**
 * A purchase on its way from locker to locker, moved by the delivery service and not by its two people.
 *
 * @property acceptedAt where the user is, like the other times; `null` until then.
 * @property collectBy the last day in the [locker]; only while it waits there.
 */
public data class Parcel(
    val number: String,
    val status: ParcelStatus,
    val locker: Locker,
    val acceptedAt: LocalDateTime? = null,
    val sentAt: LocalDateTime? = null,
    val readyAt: LocalDateTime? = null,
    val collectedAt: LocalDateTime? = null,
    val collectBy: LocalDate? = null,
)
