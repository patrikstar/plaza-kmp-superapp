package io.github.patrikstar.plaza.feature.marketplace.data

import io.github.patrikstar.plaza.feature.marketplace.contract.ListingCategories
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingConditions
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingRequest
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingSorts
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingStatuses
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingSummaryResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApi
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderEnders
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderStatuses
import io.github.patrikstar.plaza.feature.marketplace.contract.ParcelResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ParcelStatuses
import io.github.patrikstar.plaza.feature.marketplace.database.ListingEntity
import io.github.patrikstar.plaza.feature.marketplace.database.OrderEntity
import io.github.patrikstar.plaza.feature.marketplace.database.ParcelColumns
import io.github.patrikstar.plaza.feature.marketplace.domain.Listing
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingCategory
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingCondition
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingDraft
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingId
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingQuery
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingRules
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingStatus
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingSummary
import io.github.patrikstar.plaza.feature.marketplace.domain.Locker
import io.github.patrikstar.plaza.feature.marketplace.domain.LockerId
import io.github.patrikstar.plaza.feature.marketplace.domain.Order
import io.github.patrikstar.plaza.feature.marketplace.domain.OrderEnder
import io.github.patrikstar.plaza.feature.marketplace.domain.OrderId
import io.github.patrikstar.plaza.feature.marketplace.domain.OrderStatus
import io.github.patrikstar.plaza.feature.marketplace.domain.Parcel
import io.github.patrikstar.plaza.feature.marketplace.domain.ParcelStatus
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

internal fun ListingQuery.toApi(after: String?, limit: Int) = MarketplaceApi.Listings(
    text = text.trim().take(ListingRules.MAX_SEARCH_LENGTH).ifEmpty { null },
    category = category?.key,
    condition = condition?.key,
    currency = currency?.code,
    minPrice = minPrice?.amountMinor,
    maxPrice = maxPrice?.amountMinor,
    sort = if (isCheapestFirst) ListingSorts.CHEAPEST else null,
    after = after,
    limit = limit,
)

internal fun ListingSummaryResponse.toEntity(list: String) = ListingEntity(
    list = list,
    id = id,
    title = title,
    priceMinor = priceMinor,
    currencyCode = currency,
    category = category,
    condition = condition,
    city = city,
    coverPhotoId = coverPhotoId,
    publishedAt = publishedAt,
    status = status,
)

internal fun ListingSummaryResponse.toDomain(photos: PhotoUrls) = ListingSummary(
    id = ListingId(id),
    title = title,
    price = money(priceMinor, currency),
    category = categoryOf(category),
    condition = conditionOf(condition),
    city = city,
    coverUrl = photos.preview(coverPhotoId),
    status = listingStatusOf(status),
)

internal fun ListingEntity.toDomain(photos: PhotoUrls) = ListingSummary(
    id = ListingId(id),
    title = title,
    price = money(priceMinor, currencyCode),
    category = categoryOf(category),
    condition = conditionOf(condition),
    city = city,
    coverUrl = photos.preview(coverPhotoId),
    status = listingStatusOf(status),
)

internal fun ListingResponse.toDomain(photos: PhotoUrls, myId: String?, timeZone: TimeZone) = Listing(
    id = ListingId(id),
    sellerId = seller.id,
    sellerName = seller.name,
    isMine = seller.id == myId,
    title = title,
    description = description,
    price = money(priceMinor, currency),
    category = categoryOf(category),
    condition = conditionOf(condition),
    city = city,
    photos = photoIds.map(photos::photo),
    publishedOn = dayOf(publishedAt, timeZone),
    status = listingStatusOf(status),
)

internal fun OrderResponse.toEntity() = OrderEntity(
    id = id,
    listingId = listingId,
    title = title,
    coverPhotoId = coverPhotoId,
    priceMinor = priceMinor,
    currencyCode = currency,
    isMineToSell = isMineToSell,
    personId = personId,
    personName = personName,
    status = status,
    createdAt = createdAt,
    deadline = deadline,
    endedBy = endedBy,
    parcel = parcel?.toColumns(),
)

private fun ParcelResponse.toColumns() = ParcelColumns(
    number = number,
    status = status,
    lockerId = locker.id,
    city = locker.city,
    address = locker.address,
    acceptedAt = acceptedAt,
    sentAt = sentAt,
    readyAt = readyAt,
    collectedAt = collectedAt,
    collectBy = collectBy,
)

internal fun OrderEntity.toDomain(photos: PhotoUrls, timeZone: TimeZone) = Order(
    id = OrderId(id),
    listingId = ListingId(listingId),
    title = title,
    price = money(priceMinor, currencyCode),
    coverUrl = coverPhotoId?.let(photos::preview),
    isMineToSell = isMineToSell,
    personId = personId,
    personName = personName,
    status = orderStatusOf(status),
    createdOn = dayOf(createdAt, timeZone),
    deadline = deadline?.let { dayOf(it, timeZone) },
    endedBy = endedBy?.let(::orderEnderOf),
    parcel = parcel?.toDomain(timeZone),
)

private fun ParcelColumns.toDomain(timeZone: TimeZone): Parcel {
    fun Long.toTime() = Instant.fromEpochMilliseconds(this).toLocalDateTime(timeZone)
    return Parcel(
        number = number,
        status = parcelStatusOf(status),
        locker = Locker(LockerId(lockerId), city, address),
        acceptedAt = acceptedAt?.toTime(),
        sentAt = sentAt?.toTime(),
        readyAt = readyAt?.toTime(),
        collectedAt = collectedAt?.toTime(),
        collectBy = collectBy?.toTime()?.date,
    )
}

internal fun ListingDraft.toApi() = ListingRequest(
    title = title,
    description = description,
    priceMinor = price.amountMinor,
    currency = price.currency.code,
    category = category.key,
    condition = condition.key,
    city = city,
    photoIds = photos.map { it.id },
)

private fun money(minor: Long, currencyCode: String): Money =
    Money(minor, ListingRules.currencies.firstOrNull { it.code == currencyCode } ?: Currency(currencyCode, 2))

private fun dayOf(epochMillis: Long, timeZone: TimeZone) =
    Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(timeZone).date

private val ListingCategory.key: String
    get() = when (this) {
        ListingCategory.Electronics -> ListingCategories.ELECTRONICS
        ListingCategory.Home -> ListingCategories.HOME
        ListingCategory.Clothes -> ListingCategories.CLOTHES
        ListingCategory.Kids -> ListingCategories.KIDS
        ListingCategory.Sport -> ListingCategories.SPORT
        ListingCategory.Transport -> ListingCategories.TRANSPORT
        ListingCategory.Books -> ListingCategories.BOOKS
        ListingCategory.Other -> ListingCategories.OTHER
    }

private val ListingCondition.key: String
    get() = when (this) {
        ListingCondition.New -> ListingConditions.NEW
        ListingCondition.Used -> ListingConditions.USED
    }

/** A newer server may have more of them. */
private fun categoryOf(key: String): ListingCategory =
    ListingCategory.entries.firstOrNull { it.key == key } ?: ListingCategory.Other

private fun conditionOf(key: String): ListingCondition =
    ListingCondition.entries.firstOrNull { it.key == key } ?: ListingCondition.Used

/** One this app doesn't know can't be bought here either. */
private fun listingStatusOf(key: String): ListingStatus = when (key) {
    ListingStatuses.ACTIVE -> ListingStatus.Active
    ListingStatuses.SOLD -> ListingStatus.Sold
    else -> ListingStatus.Reserved
}

private fun orderStatusOf(key: String): OrderStatus = when (key) {
    OrderStatuses.PAID -> OrderStatus.Paid
    OrderStatuses.SHIPPED -> OrderStatus.Shipped
    OrderStatuses.HANDED_OVER -> OrderStatus.HandedOver
    OrderStatuses.COMPLETED -> OrderStatus.Completed
    OrderStatuses.CANCELLED -> OrderStatus.Cancelled
    else -> error("An order can't be $key")
}

private fun orderEnderOf(key: String): OrderEnder = when (key) {
    OrderEnders.BUYER -> OrderEnder.Buyer
    OrderEnders.SELLER -> OrderEnder.Seller
    OrderEnders.DELIVERY -> OrderEnder.Delivery
    else -> OrderEnder.Deadline
}

private fun parcelStatusOf(key: String): ParcelStatus = when (key) {
    ParcelStatuses.ANNOUNCED -> ParcelStatus.Announced
    ParcelStatuses.ACCEPTED -> ParcelStatus.Accepted
    ParcelStatuses.IN_TRANSIT -> ParcelStatus.InTransit
    ParcelStatuses.READY -> ParcelStatus.Ready
    ParcelStatuses.COLLECTED -> ParcelStatus.Collected
    ParcelStatuses.RETURNED -> ParcelStatus.Returned
    ParcelStatuses.CANCELLED -> ParcelStatus.Cancelled
    else -> error("A parcel can't be $key")
}
