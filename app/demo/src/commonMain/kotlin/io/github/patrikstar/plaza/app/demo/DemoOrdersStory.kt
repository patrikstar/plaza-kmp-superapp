package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.marketplace.contract.OrderEnders
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderStatuses
import io.github.patrikstar.plaza.feature.marketplace.contract.ParcelResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ParcelStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.RecipientAccountDto
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** Orders in different states when a demo starts: two of them wait for the user (ADR-050). */
internal fun demoOrders(now: Instant): List<OrderResponse> {
    fun order(
        photo: String,
        title: String,
        price: Pair<Long, String>,
        person: DemoPerson,
        status: String,
        age: Duration,
        isMineToSell: Boolean = false,
        timeLeft: Duration? = null,
        endedBy: String? = null,
        parcel: ParcelResponse? = null,
    ) = OrderResponse(
        id = demoOrderId(photo),
        listingId = "demo-$photo",
        title = title,
        coverPhotoId = photo.takeIf { it in demoPhotoIds },
        priceMinor = price.first,
        currency = price.second,
        isMineToSell = isMineToSell,
        personId = person.id,
        personName = person.name,
        status = status,
        createdAt = (now - age).toEpochMilliseconds(),
        deadline = timeLeft?.let { (now + it).toEpochMilliseconds() },
        endedBy = endedBy,
        parcel = parcel,
    )

    return listOf(
        order(
            "sofa",
            "Two-seat sofa",
            120_00L to "EUR",
            demoMarta,
            OrderStatuses.PAID,
            5.hours,
            isMineToSell = true,
            timeLeft = 6.days,
        ),
        order(
            "headphones",
            "Wireless headphones",
            70_00L to "EUR",
            demoMarko,
            OrderStatuses.SHIPPED,
            HEADPHONES_BOUGHT,
            timeLeft = 29.days,
            parcel = ParcelResponse(
                number = "730618254490",
                status = ParcelStatuses.READY,
                locker = demoLockers.first { it.id == "LVI03" },
                acceptedAt = (now - 18.hours).toEpochMilliseconds(),
                sentAt = (now - 14.hours).toEpochMilliseconds(),
                readyAt = (now - 2.hours).toEpochMilliseconds(),
                collectBy = (now - 2.hours + 3.days).toEpochMilliseconds(),
            ),
        ),
        order(
            "blocks",
            "Wooden blocks",
            300_00L to "UAH",
            demoDanylo,
            OrderStatuses.CANCELLED,
            BLOCKS_BOUGHT,
            endedBy = OrderEnders.SELLER,
        ),
        // Its listing is gone, and the photo with it.
        order(
            "jacket",
            "Winter jacket",
            800_00L to "UAH",
            demoKateryna,
            OrderStatuses.COMPLETED,
            15.days,
            isMineToSell = true,
            endedBy = OrderEnders.BUYER,
        ),
    )
}

/** The payments behind what the user bought: one is held, one came back. */
internal fun demoOrderPayments(now: Instant): List<PaymentResponse> {
    val byPhoto = demoOrders(now).associateBy { it.id }
    fun payment(photo: String, account: String, status: String, settledAt: Instant?) =
        byPhoto.getValue(demoOrderId(photo)).let { order ->
            PaymentResponse(
                id = order.id,
                accountId = demoAccountId(account),
                recipientName = order.personName,
                recipient = RecipientAccountDto(RecipientAccountDto.KIND_PERSON, order.personId),
                amountMinor = order.priceMinor,
                currency = order.currency,
                status = status,
                rejection = PaymentResponse.REJECTION_RETURNED.takeIf { status == PaymentStatuses.REJECTED },
                purpose = order.title,
                sentAt = order.createdAt,
                settledAt = settledAt?.toEpochMilliseconds(),
            )
        }
    return listOf(
        payment("headphones", EUROS, PaymentStatuses.PENDING, settledAt = null),
        payment("blocks", REGULAR, PaymentStatuses.REJECTED, settledAt = now - BLOCKS_BOUGHT + 2.hours),
    )
}

private fun demoOrderId(photo: String) = "demo-order-$photo"

private val HEADPHONES_BOUGHT = 20.hours
private val BLOCKS_BOUGHT = 2.days
