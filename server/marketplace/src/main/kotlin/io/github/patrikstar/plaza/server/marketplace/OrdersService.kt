package io.github.patrikstar.plaza.server.marketplace

import io.github.patrikstar.plaza.feature.marketplace.contract.LockerResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.LockersResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApiErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceRules
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceSignal
import io.github.patrikstar.plaza.feature.marketplace.contract.MyOrdersResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderEnders
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ParcelResponse
import io.github.patrikstar.plaza.server.common.DeliveryService
import io.github.patrikstar.plaza.server.common.HeldPayment
import io.github.patrikstar.plaza.server.common.HeldPaymentListener
import io.github.patrikstar.plaza.server.common.HeldPayments
import io.github.patrikstar.plaza.server.common.HoldEnd
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.Locker
import io.github.patrikstar.plaza.server.common.Parcel
import io.github.patrikstar.plaza.server.common.ParcelListener
import io.github.patrikstar.plaza.server.common.ParcelStatus
import io.github.patrikstar.plaza.server.common.UserDirectory
import io.github.patrikstar.plaza.server.common.conflict
import io.github.patrikstar.plaza.server.common.notFound
import io.github.patrikstar.plaza.server.common.uuid
import java.time.Clock
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

/**
 * Purchases (ADR-050). One begins when Transfers holds the buyer's money, and ends together with that hold: every change
 * that moves money is one transaction with it. Locks are taken in one order everywhere: the money, the order, the listing,
 * the parcel.
 *
 * What the buyer pays for is handed over by the seller, or sent as a parcel (ADR-051). Then the seller only puts it into a
 * locker, and the time to confirm begins when the buyer has taken it out.
 */
internal class OrdersService(
    private val store: MarketplaceStore,
    private val payments: HeldPayments,
    private val delivery: DeliveryService,
    private val users: UserDirectory,
    private val live: LiveConnections,
    private val clock: Clock,
) : HeldPaymentListener,
    ParcelListener {

    override fun accepts(payment: HeldPayment): Boolean =
        MarketplaceRecords.find(payment.heldFor)?.isSoldFor(payment) == true &&
            payment.lockerId?.let(delivery::hasLocker) != false

    override fun onHeld(payment: HeldPayment): Boolean = with(MarketplaceRecords) {
        val listing = lock(payment.heldFor)?.takeIf { it.isSoldFor(payment) } ?: return false
        if (payment.lockerId?.let { delivery.announce(payment.id, it) } == false) return false
        update(listing.copy(status = ListingStatus.Reserved))
        addOrder(
            OrderRecord(
                id = payment.id,
                listingId = listing.id,
                sellerId = listing.sellerId,
                buyerId = payment.payerId,
                title = listing.details.title,
                price = payment.amount,
                isByParcel = payment.lockerId != null,
                status = OrderStatus.Paid,
                createdAt = clock.millis(),
                deadline = deadlineIn(TIME_TO_HAND_OVER),
            ),
        )
        true
    }

    override fun announce(payment: HeldPayment) = announce(payment.payerId, payment.receiverId)

    suspend fun lockers(text: String) =
        LockersResponse(delivery.lockers(text.take(MarketplaceRules.MAX_SEARCH_LENGTH)).map { it.toResponse() })

    suspend fun mine(userId: UUID): MyOrdersResponse {
        val (orders, covers, parcels) = store.transaction {
            val orders = ordersOf(userId)
            val parcels = delivery.parcels(orders.filter { it.isByParcel }.map { it.id })
            Triple(orders, covers(orders.map { it.listingId }), parcels)
        }
        val people = users.find(orders.mapTo(mutableSetOf()) { it.otherThan(userId) })
        // Without a person the order is being deleted with them.
        return MyOrdersResponse(
            orders.mapNotNull { order ->
                people[order.otherThan(userId)]?.let {
                    order.toResponse(userId, it.name, covers[order.listingId], parcels[order.id])
                }
            },
        )
    }

    suspend fun handOver(userId: UUID, orderId: String) {
        val id = uuid(orderId)
        val changed = store.transaction {
            val order = lockOrder(id)?.takeIf { it.sellerId == userId } ?: throw orderNotFound()
            when (order.status) {
                OrderStatus.Paid -> if (order.isByParcel) {
                    if (!delivery.handIn(id)) throw orderMovedOn()
                    advance(order, OrderStatus.Shipped, TIME_TO_DELIVER)
                } else {
                    advance(order, OrderStatus.HandedOver, TIME_TO_CONFIRM)
                }
                // Sent again after a lost answer.
                OrderStatus.Shipped, OrderStatus.HandedOver, OrderStatus.Completed -> null
                OrderStatus.Cancelled -> throw orderMovedOn()
            }
        }
        changed?.let { announce(it.buyerId, it.sellerId) }
    }

    /** The buyer stands in front of the locker. */
    suspend fun collect(userId: UUID, orderId: String) {
        val id = uuid(orderId)
        val changed = store.transaction {
            val order = lockOrder(id)?.takeIf { it.buyerId == userId && it.isByParcel } ?: throw orderNotFound()
            when (order.status) {
                OrderStatus.Shipped -> {
                    if (!delivery.collect(id)) throw orderMovedOn()
                    advance(order, OrderStatus.HandedOver, TIME_TO_CHECK)
                }
                OrderStatus.HandedOver, OrderStatus.Completed -> null
                OrderStatus.Paid, OrderStatus.Cancelled -> throw orderMovedOn()
            }
        }
        changed?.let { announce(it.buyerId, it.sellerId) }
    }

    /** Only the parcel knows that it moved; an order that is over, or gone with its people, doesn't care. */
    override suspend fun onMoved(id: UUID, status: ParcelStatus) {
        val order = store.transaction { findOrder(id) } ?: return
        when (status) {
            ParcelStatus.Announced, ParcelStatus.Cancelled -> return
            ParcelStatus.Accepted, ParcelStatus.InTransit, ParcelStatus.Ready -> store.transaction {
                lockOrder(id)?.takeIf { it.status == OrderStatus.Paid }
                    ?.let { advance(it, OrderStatus.Shipped, TIME_TO_DELIVER) }
            }
            ParcelStatus.Collected -> store.transaction {
                lockOrder(id)?.takeIf { it.isBeforeHandingOver }
                    ?.let { advance(it, OrderStatus.HandedOver, TIME_TO_CHECK) }
            }
            ParcelStatus.Returned -> end(id) {
                if (it.isBeforeHandingOver) Ending(HoldEnd.Refund, OrderEnders.DELIVERY) else null
            }
        }
        announce(order.buyerId, order.sellerId)
    }

    private fun MarketplaceRecords.advance(order: OrderRecord, status: OrderStatus, time: Duration): OrderRecord =
        order.copy(status = status, deadline = deadlineIn(time)).also(::updateOrder)

    suspend fun receive(userId: UUID, orderId: String) = end(uuid(orderId)) { order ->
        if (order.buyerId != userId) throw orderNotFound()
        when (order.status) {
            OrderStatus.HandedOver -> Ending(HoldEnd.Release, OrderEnders.BUYER)
            OrderStatus.Completed -> null
            OrderStatus.Paid, OrderStatus.Shipped, OrderStatus.Cancelled -> throw orderMovedOn()
        }
    }

    suspend fun cancel(userId: UUID, orderId: String) = end(uuid(orderId)) { order ->
        val isSeller = order.sellerId == userId
        if (!isSeller && order.buyerId != userId) throw orderNotFound()
        val refund = Ending(HoldEnd.Refund, if (isSeller) OrderEnders.SELLER else OrderEnders.BUYER)
        when (order.status) {
            OrderStatus.Paid -> refund
            // Nobody has it: it comes to the buyer, or back to the seller.
            OrderStatus.Shipped -> throw orderMovedOn()
            // The buyer may have the thing already.
            OrderStatus.HandedOver -> if (isSeller) refund else throw orderMovedOn()
            OrderStatus.Cancelled -> null
            OrderStatus.Completed -> throw orderMovedOn()
        }
    }

    suspend fun due(): List<UUID> = store.transaction { dueOrders(clock.millis()) }

    /** Ends the order as its deadline says, unless somebody was faster. */
    suspend fun endOverdue(id: UUID) = end(id) { order ->
        when {
            order.deadline == null || order.deadline > clock.millis() -> null
            order.isBeforeHandingOver -> Ending(HoldEnd.Refund, OrderEnders.DEADLINE)
            else -> Ending(HoldEnd.Release, OrderEnders.DEADLINE)
        }
    }

    private class Ending(val money: HoldEnd, val by: String)

    /** @param decide how the order ends; `null` leaves it as it is. */
    private suspend fun end(id: UUID, decide: (OrderRecord) -> Ending?) {
        if (store.transaction { findOrder(id) } == null) throw orderNotFound()
        var ended: OrderRecord? = null
        payments.end(id) {
            with(MarketplaceRecords) {
                val order = lockOrder(id) ?: throw orderNotFound()
                decide(order)?.let { ending ->
                    val isSold = ending.money == HoldEnd.Release
                    val status = if (isSold) OrderStatus.Completed else OrderStatus.Cancelled
                    updateOrder(order.copy(status = status, deadline = null, endedBy = ending.by))
                    lock(order.listingId)?.let {
                        update(it.copy(status = if (isSold) ListingStatus.Sold else ListingStatus.Active))
                    }
                    if (order.isByParcel && !isSold) delivery.cancel(id)
                    ended = order
                    ending.money
                }
            }
        }
        ended?.let { announce(it.buyerId, it.sellerId) }
    }

    private fun announce(vararg people: UUID) = people.forEach { live.send(it, MarketplaceSignal.CHANGED) }

    private fun deadlineIn(time: Duration): Long = clock.millis() + time.inWholeMilliseconds

    private companion object {
        val TIME_TO_HAND_OVER = 7.days
        val TIME_TO_CONFIRM = 14.days

        /** The delivery service knows when the parcel is in the buyer's hands, not only what the seller says. */
        val TIME_TO_CHECK = 3.days

        /** For a parcel that got lost: usually it is collected or returned long before. */
        val TIME_TO_DELIVER = 30.days
    }
}

/** The buyer pays whom and what they saw: the listing may have changed since. */
private fun ListingRecord.isSoldFor(payment: HeldPayment): Boolean = status == ListingStatus.Active &&
    sellerId == payment.receiverId && details.price == payment.amount

private val HeldPayment.lockerId: String? get() = terms

private val OrderRecord.isBeforeHandingOver: Boolean
    get() = status == OrderStatus.Paid || status == OrderStatus.Shipped

private fun OrderRecord.otherThan(userId: UUID): UUID = if (sellerId == userId) buyerId else sellerId

private fun OrderRecord.toResponse(
    userId: UUID,
    personName: String,
    coverPhotoId: UUID?,
    parcel: Parcel?,
) = OrderResponse(
    id = id.toString(),
    listingId = listingId.toString(),
    title = title,
    coverPhotoId = coverPhotoId?.toString(),
    priceMinor = price.amountMinor,
    currency = price.currency.code,
    isMineToSell = sellerId == userId,
    personId = otherThan(userId).toString(),
    personName = personName,
    status = status.key,
    createdAt = createdAt,
    deadline = deadline,
    endedBy = endedBy,
    parcel = parcel?.toResponse(),
)

private fun Parcel.toResponse() = ParcelResponse(
    number = number,
    status = status.key,
    locker = locker.toResponse(),
    acceptedAt = acceptedAt,
    sentAt = sentAt,
    readyAt = readyAt,
    collectedAt = collectedAt,
    collectBy = collectBy,
)

private fun Locker.toResponse() = LockerResponse(id, city, address)

private fun orderNotFound() = notFound("This order")

private fun orderMovedOn() = conflict(MarketplaceApiErrorCodes.ORDER_MOVED_ON, "The order is further than that")
