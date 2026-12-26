package io.github.patrikstar.plaza.feature.subscriptions.data

import io.github.patrikstar.plaza.feature.subscriptions.contract.BillingSchedule
import io.github.patrikstar.plaza.feature.subscriptions.contract.ServiceResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionCategories
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionPeriods
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionRequest
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionResponse
import io.github.patrikstar.plaza.feature.subscriptions.database.ServiceEntity
import io.github.patrikstar.plaza.feature.subscriptions.database.SubscriptionEntity
import io.github.patrikstar.plaza.feature.subscriptions.domain.BillingPeriod
import io.github.patrikstar.plaza.feature.subscriptions.domain.Subscription
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionCategory
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionDraft
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionId
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionRules
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionService
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

internal fun SubscriptionResponse.toEntity() = SubscriptionEntity(
    id = id,
    name = name,
    amountMinor = amountMinor,
    currencyCode = currency,
    period = period,
    firstOn = firstOn,
    category = category,
    serviceId = serviceId,
)

internal fun ServiceResponse.toEntity() = ServiceEntity(id = id, name = name, category = category, color = color)

/** `null` for a period of a newer server: without it neither the next payment nor the price of a month is known. */
internal fun SubscriptionEntity.toDomain(service: SubscriptionService?, today: LocalDate): Subscription? {
    val firstDay = LocalDate.parse(firstOn)
    return Subscription(
        id = SubscriptionId(id),
        name = name,
        price = money(amountMinor, currencyCode),
        period = BillingPeriod.entries.firstOrNull { it.key == period } ?: return null,
        firstOn = firstDay,
        nextOn = BillingSchedule.nextOn(firstDay, period, from = today) ?: return null,
        category = categoryOf(category),
        service = service,
    )
}

internal fun ServiceEntity.toDomain() = SubscriptionService(
    id = id,
    name = name,
    category = categoryOf(category),
    color = color.removePrefix("#").toInt(radix = 16),
)

internal fun SubscriptionDraft.toApi(timeZone: TimeZone) = SubscriptionRequest(
    name = name,
    amountMinor = price.amountMinor,
    currency = price.currency.code,
    period = period.key,
    firstOn = firstOn.toString(),
    timeZone = timeZone.id,
    category = category.key,
    serviceId = serviceId,
)

private fun money(minor: Long, currencyCode: String): Money =
    Money(minor, SubscriptionRules.currencies.firstOrNull { it.code == currencyCode } ?: Currency(currencyCode, 2))

private val BillingPeriod.key: String
    get() = when (this) {
        BillingPeriod.Week -> SubscriptionPeriods.WEEK
        BillingPeriod.Month -> SubscriptionPeriods.MONTH
        BillingPeriod.Quarter -> SubscriptionPeriods.QUARTER
        BillingPeriod.Year -> SubscriptionPeriods.YEAR
    }

private val SubscriptionCategory.key: String
    get() = when (this) {
        SubscriptionCategory.Groceries -> SubscriptionCategories.GROCERIES
        SubscriptionCategory.Dining -> SubscriptionCategories.DINING
        SubscriptionCategory.Transport -> SubscriptionCategories.TRANSPORT
        SubscriptionCategory.Housing -> SubscriptionCategories.HOUSING
        SubscriptionCategory.Health -> SubscriptionCategories.HEALTH
        SubscriptionCategory.Entertainment -> SubscriptionCategories.ENTERTAINMENT
        SubscriptionCategory.Shopping -> SubscriptionCategories.SHOPPING
        SubscriptionCategory.Other -> SubscriptionCategories.OTHER
    }

/** A newer server may have more of them. */
private fun categoryOf(key: String): SubscriptionCategory =
    SubscriptionCategory.entries.firstOrNull { it.key == key } ?: SubscriptionCategory.Other
