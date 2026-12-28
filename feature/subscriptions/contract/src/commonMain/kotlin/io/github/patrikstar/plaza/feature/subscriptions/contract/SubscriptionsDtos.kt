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
 * @property cardId my card that the bank charges on every payment day; `null` when I pay in another way.
 * @property charge the last one that was tried.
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
    val cardId: String? = null,
    val charge: ChargeResponse? = null,
)

/**
 * A payment from a card (ADR-052).
 *
 * @property dueOn the day it is for, ISO 8601.
 * @property status one of [ChargeStatuses].
 * @property problem one of [ChargeProblems], unless it is paid.
 */
@Serializable
public data class ChargeResponse(val dueOn: String, val status: String, val problem: String? = null)

/**
 * As in [SubscriptionResponse].
 *
 * @property currency one of [SubscriptionsRules.CURRENCIES].
 * @property cardId its account must be in [currency].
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
    val cardId: String? = null,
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

/** Values of a charge's `status`. */
public object ChargeStatuses {
    public const val PAID: String = "paid"

    /** It is tried again, every hour for three days. */
    public const val FAILED: String = "failed"

    /** This day is given up; the next one is tried as usual. */
    public const val MISSED: String = "missed"
}

/** Values of a charge's `problem`. */
public object ChargeProblems {
    public const val NOT_ENOUGH_MONEY: String = "not_enough_money"
    public const val CARD_FROZEN: String = "card_frozen"

    /**
     * It is closed, alone or with its account. The subscription has no card any more, and the day may still be to come:
     * another card chosen before it pays as usual.
     */
    public const val CARD_GONE: String = "card_gone"
}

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
