package io.github.patrikstar.plaza.feature.marketplace.domain

import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.jvm.JvmInline
import kotlinx.datetime.LocalDate

@JvmInline
public value class OrderId(public val value: String)

/** In the order they happen. */
public enum class OrderStatus {
    /** The money is held; the seller has to hand the thing over. */
    Paid,

    /** The delivery service has the parcel, until the buyer collects it. */
    Shipped,

    /** The buyer has to confirm that they have it, and that it is what they bought. */
    HandedOver,

    /** The seller has the money. */
    Completed,

    /** The buyer has the money back. */
    Cancelled,
}

public enum class OrderEnder {
    Buyer,
    Seller,

    /** Nobody did anything until [Order.deadline]. */
    Deadline,

    /** Nobody collected the parcel. */
    Delivery,
}

/**
 * A purchase, as one of its two people sees it (ADR-050). Its money is held from the start until the end.
 *
 * @property title of the listing when it was bought, like [price].
 * @property coverUrl `null` once the listing and its photos are gone.
 * @property personId the user id of the other one: the seller of what I bought, or the buyer of what I sold.
 * @property createdOn the day where the user is, like [deadline].
 * @property deadline when the order ends by itself; `null` once it is over.
 * @property endedBy `null` until it is over.
 * @property parcel `null` when the two people meet.
 */
public data class Order(
    val id: OrderId,
    val listingId: ListingId,
    val title: String,
    val price: Money,
    val coverUrl: String?,
    val isMineToSell: Boolean,
    val personId: String,
    val personName: String,
    val status: OrderStatus,
    val createdOn: LocalDate,
    val deadline: LocalDate?,
    val endedBy: OrderEnder?,
    val parcel: Parcel? = null,
) {
    val canHandOver: Boolean get() = isMineToSell && status == OrderStatus.Paid

    /** The buyer stands in front of the locker. */
    val canCollect: Boolean
        get() = !isMineToSell && status == OrderStatus.Shipped && parcel?.status == ParcelStatus.Ready

    val canConfirmReceived: Boolean get() = !isMineToSell && status == OrderStatus.HandedOver

    /**
     * Once it is handed over, the buyer may have the thing already: then only the seller can. Nobody can stop a parcel on
     * its way.
     */
    val canCancel: Boolean
        get() = status == OrderStatus.Paid || (isMineToSell && status == OrderStatus.HandedOver)
}
