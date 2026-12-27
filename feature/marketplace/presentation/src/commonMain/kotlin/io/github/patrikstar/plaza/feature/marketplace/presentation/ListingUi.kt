package io.github.patrikstar.plaza.feature.marketplace.presentation

import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.clockTime
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingCategory
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingCondition
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingStatus
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingSummary
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.minus
import kotlinx.datetime.number

/** A listing in the feed or among mine. */
public data class ListingItem(
    val id: String,
    val title: String,
    val price: String,
    val condition: ConditionUi,
    val city: String,
    val coverUrl: String,
    val status: ListingStatusUi = ListingStatusUi.Active,
)

public enum class CategoryUi { Electronics, Home, Clothes, Kids, Sport, Transport, Books, Other }

public enum class ConditionUi { New, Used }

public enum class ListingStatusUi { Active, Reserved, Sold }

/** @property month 1 to 12. */
public data class MarketplaceDayUi(
    val year: Int,
    val month: Int,
    val day: Int,
    val isToday: Boolean,
    val isYesterday: Boolean,
)

/** @property time 24-hour, `14:05`: the format both of the app's languages use. */
public data class MomentUi(val day: MarketplaceDayUi, val time: String)

internal fun LocalDateTime.toUi(today: LocalDate) = MomentUi(
    day = date.toUi(today),
    time = clockTime(hour, minute),
)

internal fun ListingSummary.toItem(moneyFormatter: MoneyFormatter) = ListingItem(
    id = id.value,
    title = title,
    price = moneyFormatter.formatAbsolute(price),
    condition = condition.toUi(),
    city = city,
    coverUrl = coverUrl,
    status = status.toUi(),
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

internal fun ListingStatus.toUi(): ListingStatusUi = when (this) {
    ListingStatus.Active -> ListingStatusUi.Active
    ListingStatus.Reserved -> ListingStatusUi.Reserved
    ListingStatus.Sold -> ListingStatusUi.Sold
}

internal fun LocalDate.toUi(today: LocalDate) = MarketplaceDayUi(
    year = year,
    month = month.number,
    day = day,
    isToday = this == today,
    isYesterday = this == today.minus(DatePeriod(days = 1)),
)
