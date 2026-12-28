package io.github.patrikstar.plaza.feature.subscriptions.domain

import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.jvm.JvmInline
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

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
 * @property nextOn the next payment that isn't made yet: today or later, where the user is.
 * @property service what it is in the catalogue; `null` for one added by hand.
 * @property cardId my card that the bank charges on every payment day; `null` when I pay in another way.
 * @property charge the last one that was tried.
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
    val cardId: String? = null,
    val charge: Charge? = null,
) {
    /** What went wrong with the last payment, while there is still something to do about it. */
    public fun problemOn(today: LocalDate): Charge? = charge?.takeIf {
        when {
            it.status == ChargeStatus.Paid -> false
            it.status == ChargeStatus.Failed -> true
            it.problem == ChargeProblem.CardGone -> cardId == null
            else -> it.dueOn.daysUntil(today) <= MISSED_SHOWN_DAYS
        }
    }

    private companion object {
        /** A year later nobody has to know. */
        const val MISSED_SHOWN_DAYS = 10
    }
}

/**
 * A payment from a card.
 *
 * @property dueOn the day it is for.
 * @property problem `null` when it is paid, and for a reason of a newer server.
 */
public data class Charge(val dueOn: LocalDate, val status: ChargeStatus, val problem: ChargeProblem? = null)

public enum class ChargeStatus {
    Paid,

    /** It is tried again, every hour for three days. */
    Failed,

    /** This day is given up. */
    Missed,
}

/** [CardGone]: it is closed, and the subscription has no card any more. The day may still be to come. */
public enum class ChargeProblem { NotEnoughMoney, CardFrozen, CardGone }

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
    val cardId: String? = null,
)
