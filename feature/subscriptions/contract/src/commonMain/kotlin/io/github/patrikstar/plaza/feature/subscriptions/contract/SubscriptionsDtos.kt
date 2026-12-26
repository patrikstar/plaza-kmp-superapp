package io.github.patrikstar.plaza.feature.subscriptions.contract

import kotlinx.serialization.Serializable

/** @property subscriptions all of them; there are few. */
@Serializable
public data class SubscriptionsResponse(val subscriptions: List<SubscriptionResponse>)

/**
 * @property period one of [SubscriptionPeriods].
 * @property firstOn the date of the first payment, ISO 8601; [BillingSchedule] counts the others from it.
 * @property category one of [SubscriptionCategories].
 * @property serviceId a service of the catalogue; `null` for one added by hand.
 */
@Serializable
public data class SubscriptionResponse(
    val id: String,
    val name: String,
    val amountMinor: Long,
    val currency: String,
    val period: String,
    val firstOn: String,
    val category: String,
    val serviceId: String? = null,
)

/**
 * As in [SubscriptionResponse].
 *
 * @property currency one of [SubscriptionsRules.CURRENCIES].
 * @property timeZone the IANA id of the device's: a day begins when it begins for the user.
 */
@Serializable
public data class SubscriptionRequest(
    val name: String,
    val amountMinor: Long,
    val currency: String,
    val period: String,
    val firstOn: String,
    val timeZone: String,
    val category: String,
    val serviceId: String? = null,
)

/** @property services by name. */
@Serializable
public data class ServicesResponse(val services: List<ServiceResponse>)

/**
 * @property category one of [SubscriptionCategories].
 * @property color of the brand, as `#RRGGBB`.
 */
@Serializable
public data class ServiceResponse(val id: String, val name: String, val category: String, val color: String)

/** Values of `period`. */
public object SubscriptionPeriods {
    public const val WEEK: String = "week"
    public const val MONTH: String = "month"

    /** Three months. */
    public const val QUARTER: String = "quarter"
    public const val YEAR: String = "year"
    public val ALL: List<String> = listOf(WEEK, MONTH, QUARTER, YEAR)
}

/** Values of `category`: the preset ones of Budget. */
public object SubscriptionCategories {
    public const val GROCERIES: String = "groceries"
    public const val DINING: String = "dining"
    public const val TRANSPORT: String = "transport"
    public const val HOUSING: String = "housing"
    public const val HEALTH: String = "health"
    public const val ENTERTAINMENT: String = "entertainment"
    public const val SHOPPING: String = "shopping"
    public const val OTHER: String = "other"
    public val ALL: List<String> =
        listOf(GROCERIES, DINING, TRANSPORT, HOUSING, HEALTH, ENTERTAINMENT, SHOPPING, OTHER)
}
