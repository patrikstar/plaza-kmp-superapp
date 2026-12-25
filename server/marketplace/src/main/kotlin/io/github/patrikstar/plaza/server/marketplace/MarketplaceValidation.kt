package io.github.patrikstar.plaza.server.marketplace

import io.github.patrikstar.plaza.feature.marketplace.contract.ListingCategories
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingConditions
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingRequest
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingSorts
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApi
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceRules
import io.github.patrikstar.plaza.server.common.bankCurrency
import io.github.patrikstar.plaza.server.common.parseUuid
import io.github.patrikstar.plaza.server.common.textError
import io.github.patrikstar.plaza.server.common.uuid
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.contract.FieldError
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import io.github.patrikstar.plaza.shared.kernel.Money
import java.util.UUID

/** What a seller says about a thing, checked. */
internal data class ListingDetails(
    val title: String,
    val description: String,
    val price: Money,
    val category: String,
    val condition: String,
    val city: String,
)

/** @property words in small letters; a listing must have all of them. */
internal class ListingQuery(
    val words: List<String>,
    val category: String?,
    val condition: String?,
    val currency: String?,
    val minPrice: Long?,
    val maxPrice: Long?,
    val isCheapestFirst: Boolean,
    val after: ListingCursor?,
    val limit: Int,
)

/** The last listing of a page: [value] is what the page is sorted by, the time or the price. */
internal data class ListingCursor(val value: Long, val id: UUID) {
    fun encode(): String = "${value}_$id"

    companion object {
        fun decode(text: String): ListingCursor? {
            val value = text.substringBefore('_').toLongOrNull() ?: return null
            return parseUuid(text.substringAfter('_'))?.let { ListingCursor(value, it) }
        }
    }
}

internal fun ListingRequest.validatedDetails(): ListingDetails {
    val title = title.trim()
    val description = description.trim()
    val city = city.trim()
    val errors = listOfNotNull(
        textError(title, MarketplaceRules.MAX_TITLE_LENGTH)?.let { FieldError("title", it) },
        descriptionError(description)?.let { FieldError("description", it) },
        textError(city, MarketplaceRules.MAX_CITY_LENGTH)?.let { FieldError("city", it) },
        invalid("priceMinor") { priceMinor !in 1..MarketplaceRules.MAX_PRICE_MINOR },
        invalid("currency") { currency !in MarketplaceRules.CURRENCIES },
        invalid("category") { category !in ListingCategories.ALL },
        invalid("condition") { condition !in ListingConditions.ALL },
        photosError(photoIds)?.let { FieldError("photoIds", it) },
    )
    if (errors.isNotEmpty()) throw validationFailed(errors)
    return ListingDetails(title, description, Money(priceMinor, bankCurrency(currency)), category, condition, city)
}

internal fun MarketplaceApi.Listings.validated(): ListingQuery {
    val isCheapestFirst = sort == ListingSorts.CHEAPEST
    val needsCurrency = isCheapestFirst || minPrice != null || maxPrice != null
    val cursor = after?.let(ListingCursor::decode)
    val errors = listOfNotNull(
        FieldError("q", ValidationCodes.TOO_LONG).takeIf { text.orEmpty().length > MarketplaceRules.MAX_SEARCH_LENGTH },
        invalid("q") { '\u0000' in text.orEmpty() },
        invalid("category") { category != null && category !in ListingCategories.ALL },
        invalid("condition") { condition != null && condition !in ListingConditions.ALL },
        invalid("currency") { currency != null && currency !in MarketplaceRules.CURRENCIES },
        FieldError("currency", ValidationCodes.REQUIRED).takeIf { needsCurrency && currency == null },
        invalid("sort") { sort != null && sort !in ListingSorts.ALL },
        invalid("after") { after != null && cursor == null },
        invalid("limit") { limit != null && limit !in 1..MarketplaceRules.MAX_PAGE_SIZE },
    )
    if (errors.isNotEmpty()) throw validationFailed(errors)
    return ListingQuery(
        words = text.orEmpty().lowercase().split(WHITESPACE).filter(String::isNotEmpty),
        category = category,
        condition = condition,
        currency = currency,
        minPrice = minPrice,
        maxPrice = maxPrice,
        isCheapestFirst = isCheapestFirst,
        after = cursor,
        limit = limit ?: MarketplaceRules.DEFAULT_PAGE_SIZE,
    )
}

internal fun ListingRequest.photoUuids(): List<UUID> = photoIds.map(::uuid)

private fun invalid(field: String, isInvalid: () -> Boolean): FieldError? =
    FieldError(field, ValidationCodes.INVALID_FORMAT).takeIf { isInvalid() }

/** Unlike the title it may have several lines. */
private fun descriptionError(text: String): String? = when {
    text.isEmpty() -> ValidationCodes.REQUIRED
    text.length > MarketplaceRules.MAX_DESCRIPTION_LENGTH -> ValidationCodes.TOO_LONG
    text.any { it.isISOControl() && it !in "\n\r\t" } -> ValidationCodes.INVALID_FORMAT
    else -> null
}

private fun photosError(ids: List<String>): String? = when {
    ids.isEmpty() -> ValidationCodes.REQUIRED
    ids.size > MarketplaceRules.MAX_PHOTOS -> ValidationCodes.TOO_LONG
    ids.distinct().size != ids.size -> ValidationCodes.INVALID_FORMAT
    else -> null
}

private val WHITESPACE = Regex("\\s+")
