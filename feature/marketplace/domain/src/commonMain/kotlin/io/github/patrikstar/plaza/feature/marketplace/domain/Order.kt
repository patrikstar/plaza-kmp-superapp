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

    /** The buyer has to confirm that they have it. */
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
) {
    val canHandOver: Boolean get() = isMineToSell && status == OrderStatus.Paid

    val canConfirmReceived: Boolean get() = !isMineToSell && status == OrderStatus.HandedOver

    /** Once it is handed over, the buyer may have the thing already: then only the seller can. */
    val canCancel: Boolean
        get() = status == OrderStatus.Paid || (isMineToSell && status == OrderStatus.HandedOver)
}
