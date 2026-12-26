package io.github.patrikstar.plaza.server.marketplace

import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApiErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceSignal
import io.github.patrikstar.plaza.feature.marketplace.contract.MyOrdersResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderEnders
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderResponse
import io.github.patrikstar.plaza.server.common.HeldPayment
import io.github.patrikstar.plaza.server.common.HeldPaymentListener
import io.github.patrikstar.plaza.server.common.HeldPayments
import io.github.patrikstar.plaza.server.common.HoldEnd
import io.github.patrikstar.plaza.server.common.LiveConnections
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
 * that moves money is one transaction with it. Locks are taken in one order everywhere: the money, the order, the listing.
 */
internal class OrdersService(
    private val store: MarketplaceStore,
    private val payments: HeldPayments,
    private val users: UserDirectory,
    private val live: LiveConnections,
    private val clock: Clock,
) : HeldPaymentListener {

    override fun accepts(payment: HeldPayment): Boolean =
        MarketplaceRecords.find(payment.heldFor)?.isSoldFor(payment) == true

    override fun onHeld(payment: HeldPayment): Boolean = with(MarketplaceRecords) {
        val listing = lock(payment.heldFor)?.takeIf { it.isSoldFor(payment) } ?: return false
        update(listing.copy(status = ListingStatus.Reserved))
        addOrder(
            OrderRecord(
                id = payment.id,
                listingId = listing.id,
                sellerId = listing.sellerId,
                buyerId = payment.payerId,
                title = listing.details.title,
                price = payment.amount,
                status = OrderStatus.Paid,
                createdAt = clock.millis(),
                deadline = deadlineIn(TIME_TO_HAND_OVER),
            ),
        )
        true
    }

    override fun announce(payment: HeldPayment) = announce(payment.payerId, payment.receiverId)

    suspend fun mine(userId: UUID): MyOrdersResponse {
        val (orders, covers) = store.transaction {
            val orders = ordersOf(userId)
            orders to covers(orders.map { it.listingId })
        }
        val people = users.find(orders.mapTo(mutableSetOf()) { it.otherThan(userId) })
        // Without a person the order is being deleted with them.
        return MyOrdersResponse(
            orders.mapNotNull { order ->
                people[order.otherThan(userId)]?.let { order.toResponse(userId, it.name, covers[order.listingId]) }
            },
        )
    }

    suspend fun handOver(userId: UUID, orderId: String) {
        val id = uuid(orderId)
        val changed = store.transaction {
            val order = lockOrder(id)?.takeIf { it.sellerId == userId } ?: throw orderNotFound()
            when (order.status) {
                OrderStatus.Paid -> order.also {
                    val deadline = deadlineIn(TIME_TO_CONFIRM)
                    updateOrder(it.copy(status = OrderStatus.HandedOver, deadline = deadline))
                }
                // Sent again after a lost answer.
                OrderStatus.HandedOver, OrderStatus.Completed -> null
                OrderStatus.Cancelled -> throw orderMovedOn()
            }
        }
        changed?.let { announce(it.buyerId, it.sellerId) }
    }

    suspend fun receive(userId: UUID, orderId: String) = end(uuid(orderId)) { order ->
        if (order.buyerId != userId) throw orderNotFound()
        when (order.status) {
            OrderStatus.HandedOver -> Ending(HoldEnd.Release, OrderEnders.BUYER)
            OrderStatus.Completed -> null
            OrderStatus.Paid, OrderStatus.Cancelled -> throw orderMovedOn()
        }
    }

    suspend fun cancel(userId: UUID, orderId: String) = end(uuid(orderId)) { order ->
        val isSeller = order.sellerId == userId
        if (!isSeller && order.buyerId != userId) throw orderNotFound()
        val refund = Ending(HoldEnd.Refund, if (isSeller) OrderEnders.SELLER else OrderEnders.BUYER)
        when (order.status) {
            OrderStatus.Paid -> refund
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
            order.status == OrderStatus.Paid -> Ending(HoldEnd.Refund, OrderEnders.DEADLINE)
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
    }
}

/** The buyer pays whom and what they saw: the listing may have changed since. */
private fun ListingRecord.isSoldFor(payment: HeldPayment): Boolean = status == ListingStatus.Active &&
    sellerId == payment.receiverId && details.price == payment.amount

private fun OrderRecord.otherThan(userId: UUID): UUID = if (sellerId == userId) buyerId else sellerId

private fun OrderRecord.toResponse(userId: UUID, personName: String, coverPhotoId: UUID?) = OrderResponse(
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
)

private fun orderNotFound() = notFound("This order")

private fun orderMovedOn() = conflict(MarketplaceApiErrorCodes.ORDER_MOVED_ON, "The order is further than that")
