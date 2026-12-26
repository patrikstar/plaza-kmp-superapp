package io.github.patrikstar.plaza.feature.subscriptions.domain

import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.jvm.JvmInline
import kotlinx.datetime.LocalDate

@JvmInline
public value class SubscriptionId(public val value: String)

/** @property perYear how many payments a year has. */
public enum class BillingPeriod(public val perYear: Int) {
    Week(52),
    Month(12),

    /** Three months. */
    Quarter(4),
    Year(1),
}

/** What it is for. The same as the preset ones of Budget. */
public enum class SubscriptionCategory { Groceries, Dining, Transport, Housing, Health, Entertainment, Shopping, Other }

/**
 * What the user pays for again and again (ADR-052).
 *
 * @property price of one [period].
 * @property firstOn the first payment; every other date is counted from it.
 * @property nextOn today or later, where the user is.
 * @property service what it is in the catalogue; `null` for one added by hand.
 */
public data class Subscription(
    val id: SubscriptionId,
    val name: String,
    val price: Money,
    val period: BillingPeriod,
    val firstOn: LocalDate,
    val nextOn: LocalDate,
    val category: SubscriptionCategory,
    val service: SubscriptionService? = null,
)

/**
 * A known service to choose from.
 *
 * @property id stable: the UIs find its icon by it.
 * @property color of the brand, as `0xRRGGBB`.
 */
public data class SubscriptionService(
    val id: String,
    val name: String,
    val category: SubscriptionCategory,
    val color: Int,
)

/** What the user fills in. */
public data class SubscriptionDraft(
    val name: String,
    val price: Money,
    val period: BillingPeriod,
    val firstOn: LocalDate,
    val category: SubscriptionCategory,
    val serviceId: String? = null,
)
