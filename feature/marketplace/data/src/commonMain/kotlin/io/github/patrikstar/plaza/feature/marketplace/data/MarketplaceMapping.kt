package io.github.patrikstar.plaza.feature.marketplace.data

import io.github.patrikstar.plaza.feature.marketplace.contract.ListingCategories
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingConditions
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingRequest
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingSorts
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingSummaryResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApi
import io.github.patrikstar.plaza.feature.marketplace.database.ListingEntity
import io.github.patrikstar.plaza.feature.marketplace.domain.Listing
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingCategory
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingCondition
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingDraft
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingId
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingQuery
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingRules
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingSummary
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
)

internal fun ListingSummaryResponse.toDomain(photos: PhotoUrls) = ListingSummary(
    id = ListingId(id),
    title = title,
    price = money(priceMinor, currency),
    category = categoryOf(category),
    condition = conditionOf(condition),
    city = city,
    coverUrl = photos.preview(coverPhotoId),
)

internal fun ListingEntity.toDomain(photos: PhotoUrls) = ListingSummary(
    id = ListingId(id),
    title = title,
    price = money(priceMinor, currencyCode),
    category = categoryOf(category),
    condition = conditionOf(condition),
    city = city,
    coverUrl = photos.preview(coverPhotoId),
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
    publishedOn = Instant.fromEpochMilliseconds(publishedAt).toLocalDateTime(timeZone).date,
)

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
