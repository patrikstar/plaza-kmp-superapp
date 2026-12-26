package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingStatuses
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApiErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceSignal
import io.github.patrikstar.plaza.feature.marketplace.contract.MyOrdersResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderEnders
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderStatuses
import io.github.patrikstar.plaza.feature.marketplace.contract.ParcelResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ParcelStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentRequest
import io.ktor.http.HttpStatusCode
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/**
 * Purchases of the demo, as in `server/marketplace` (ADR-050): the user buys and sells, and the other person does their
 * step a few seconds later, and so does the delivery service (ADR-051). No deadline comes: a demo doesn't last a week.
 *
 * @param listings of the marketplace; a purchase changes their status.
 * @param endHold gives the money of a payment to the seller (`true`) or back to the user.
 */
internal class DemoOrders(
    private val clock: Clock,
    private val listings: MutableMap<String, ListingResponse>,
    private val accounts: DemoAccounts,
    private val happen: Happen,
    private val endHold: (paymentId: String, isReleased: Boolean) -> Unit,
) {
    private val orders = demoOrders(clock.now()).associateByTo(LinkedHashMap()) { it.id }

    fun mine() = MyOrdersResponse(orders.values.sortedByDescending { it.createdAt })

    /** Begins a purchase with the payment [paymentId]; `false` if this can't be bought, or not for this money. */
    fun buy(paymentId: String, request: PaymentRequest, currency: String): Boolean {
        val listing = listings[request.heldFor]?.takeIf {
            it.status == ListingStatuses.ACTIVE && it.seller.id == request.recipient.value &&
                it.priceMinor == request.amountMinor && it.currency == currency
        } ?: return false
        val locker = request.heldTerms?.let { id -> demoLockers.find { it.id == id } ?: return false }
        listings[listing.id] = listing.copy(status = ListingStatuses.RESERVED)
        orders[paymentId] = OrderResponse(
            id = paymentId,
            listingId = listing.id,
            title = listing.title,
            coverPhotoId = listing.photoIds.first(),
            priceMinor = listing.priceMinor,
            currency = listing.currency,
            isMineToSell = false,
            personId = listing.seller.id,
            personName = listing.seller.name,
            status = OrderStatuses.PAID,
            createdAt = clock.now().toEpochMilliseconds(),
            deadline = deadlineIn(TIME_TO_HAND_OVER),
            parcel = locker?.let { ParcelResponse(PARCEL_NUMBER, ParcelStatuses.ANNOUNCED, it) },
        )
        tellTheApp()
        later {
            when {
                orders.getValue(paymentId).status != OrderStatuses.PAID -> Unit
                locker == null -> handOver(paymentId)
                else -> send(paymentId)
            }
        }
        return true
    }

    /** @param step the last part of the address, such as `received`. */
    fun answer(id: String, step: String): DemoAnswer {
        val order = orders[id] ?: return DemoAnswer.notFound
        val isPaid = order.status == OrderStatuses.PAID
        val isHandedOver = order.status == OrderStatuses.HANDED_OVER
        when (step) {
            "handed-over" -> when {
                !order.isMineToSell -> return DemoAnswer.notFound
                isPaid -> {
                    handOver(id)
                    later { if (orders.getValue(id).status == OrderStatuses.HANDED_OVER) end(id, OrderEnders.BUYER) }
                }
                order.status == OrderStatuses.CANCELLED -> return movedOn()
            }
            "collected" -> when {
                order.isMineToSell || order.parcel == null -> return DemoAnswer.notFound
                order.parcel?.status == ParcelStatuses.READY -> collect(order)
                order.parcel?.status != ParcelStatuses.COLLECTED -> return movedOn()
            }
            "received" -> when {
                order.isMineToSell -> return DemoAnswer.notFound
                isHandedOver -> end(id, OrderEnders.BUYER)
                order.status != OrderStatuses.COMPLETED -> return movedOn()
            }
            "cancelled" -> when {
                isPaid || (isHandedOver && order.isMineToSell) -> cancel(id)
                order.status != OrderStatuses.CANCELLED -> return movedOn()
            }
            else -> return DemoAnswer.notFound
        }
        tellTheApp()
        return DemoAnswer.done
    }

    private fun handOver(id: String) {
        val order = orders.getValue(id)
        orders[id] = order.copy(status = OrderStatuses.HANDED_OVER, deadline = deadlineIn(TIME_TO_CONFIRM))
    }

    /** From here on only the buyer can do something, once it is in the locker. */
    private fun send(id: String) {
        val order = orders.getValue(id)
        orders[id] = order.copy(status = OrderStatuses.SHIPPED, deadline = deadlineIn(TIME_TO_DELIVER))
        moveParcel(id) { copy(status = ParcelStatuses.ACCEPTED, acceptedAt = now()) }
        later {
            moveParcel(id) { copy(status = ParcelStatuses.IN_TRANSIT, sentAt = now()) }
            later {
                moveParcel(id) {
                    copy(status = ParcelStatuses.READY, readyAt = now(), collectBy = deadlineIn(TIME_TO_COLLECT))
                }
            }
        }
    }

    private fun collect(order: OrderResponse) {
        orders[order.id] = order.copy(status = OrderStatuses.HANDED_OVER, deadline = deadlineIn(TIME_TO_CHECK))
        moveParcel(order.id) { copy(status = ParcelStatuses.COLLECTED, collectedAt = now(), collectBy = null) }
    }

    private fun moveParcel(id: String, move: ParcelResponse.() -> ParcelResponse) {
        val order = orders.getValue(id)
        orders[id] = order.copy(parcel = order.parcel?.move())
    }

    /** The seller has the money. */
    private fun end(id: String, by: String) {
        val order = orders.getValue(id)
        close(order, OrderStatuses.COMPLETED, by, ListingStatuses.SOLD)
        if (!order.isMineToSell) {
            endHold(id, true)
        } else {
            accounts.findOpenIn(order.currency)?.let {
                accounts.add(it.id, order.priceMinor, TransactionKinds.PAYMENT_IN, order.personName)
            }
        }
    }

    private fun cancel(id: String) {
        val order = orders.getValue(id)
        val me = if (order.isMineToSell) OrderEnders.SELLER else OrderEnders.BUYER
        close(order, OrderStatuses.CANCELLED, me, ListingStatuses.ACTIVE)
        if (!order.isMineToSell) endHold(id, false)
    }

    private fun close(order: OrderResponse, status: String, by: String, listingStatus: String) {
        orders[order.id] = order.copy(status = status, deadline = null, endedBy = by)
        if (order.status == OrderStatuses.PAID) moveParcel(order.id) { copy(status = ParcelStatuses.CANCELLED) }
        listings[order.listingId]?.let { listings[it.id] = it.copy(status = listingStatus) }
    }

    private fun later(change: () -> Unit) = happen {
        delay(ANSWER_TIME)
        step {
            change()
            MarketplaceSignal.CHANGED
        }
    }

    private fun tellTheApp() = happen { step { MarketplaceSignal.CHANGED } }

    private fun now() = clock.now().toEpochMilliseconds()

    private fun deadlineIn(time: Duration) = (clock.now() + time).toEpochMilliseconds()

    private fun movedOn() = DemoAnswer.problem(HttpStatusCode.Conflict, MarketplaceApiErrorCodes.ORDER_MOVED_ON)

    private companion object {
        /** As on the server. */
        val TIME_TO_HAND_OVER = 7.days
        val TIME_TO_CONFIRM = 14.days
        val TIME_TO_CHECK = 3.days
        val TIME_TO_COLLECT = 3.days
        val TIME_TO_DELIVER = 30.days
        const val PARCEL_NUMBER = "482105739164"

        /** Long enough to look at the order, and to cancel it. */
        val ANSWER_TIME = 8.seconds
    }
}
