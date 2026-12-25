package io.github.patrikstar.plaza.feature.marketplace.presentation

import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingCategory
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingCondition
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingSummary

/** A listing in the feed or among mine. */
public data class ListingItem(
    val id: String,
    val title: String,
    val price: String,
    val condition: ConditionUi,
    val city: String,
    val coverUrl: String,
)

public enum class CategoryUi { Electronics, Home, Clothes, Kids, Sport, Transport, Books, Other }

public enum class ConditionUi { New, Used }

internal fun ListingSummary.toItem(moneyFormatter: MoneyFormatter) = ListingItem(
    id = id.value,
    title = title,
    price = moneyFormatter.formatAbsolute(price),
    condition = condition.toUi(),
    city = city,
    coverUrl = coverUrl,
)

internal fun ListingCategory.toUi(): CategoryUi = when (this) {
    ListingCategory.Electronics -> CategoryUi.Electronics
    ListingCategory.Home -> CategoryUi.Home
    ListingCategory.Clothes -> CategoryUi.Clothes
    ListingCategory.Kids -> CategoryUi.Kids
    ListingCategory.Sport -> CategoryUi.Sport
    ListingCategory.Transport -> CategoryUi.Transport
    ListingCategory.Books -> CategoryUi.Books
    ListingCategory.Other -> CategoryUi.Other
}

internal fun CategoryUi.toDomain(): ListingCategory = ListingCategory.entries.first { it.toUi() == this }

internal fun ListingCondition.toUi(): ConditionUi = when (this) {
    ListingCondition.New -> ConditionUi.New
    ListingCondition.Used -> ConditionUi.Used
}

internal fun ConditionUi.toDomain(): ListingCondition = ListingCondition.entries.first { it.toUi() == this }
