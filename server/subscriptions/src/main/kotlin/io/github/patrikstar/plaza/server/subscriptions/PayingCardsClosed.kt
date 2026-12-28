package io.github.patrikstar.plaza.server.subscriptions

import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeProblems
import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeStatuses
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsSignal
import io.github.patrikstar.plaza.server.common.ClosedCardsListener
import io.github.patrikstar.plaza.server.common.LiveConnections
import java.time.Clock
import java.util.UUID
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/**
 * Turns paying off as soon as a card is closed, so its owner can choose another one before the payment day and not after it
 * (ADR-052 Amendment 1). Works in whatever transaction is open on the thread: [SubscriptionsRecords] do too.
 */
internal class PayingCardsClosed(private val live: LiveConnections, private val clock: Clock) : ClosedCardsListener {

    override fun onClosed(cardIds: Set<UUID>): Boolean {
        val paid = SubscriptionsRecords.lockPaidWith(cardIds)
        paid.forEach(::turnOff)
        return paid.isNotEmpty()
    }

    override fun announce(owner: UUID) = live.send(owner, SubscriptionsSignal.CHANGED)

    private fun turnOff(subscription: SubscriptionRecord) {
        val last = SubscriptionsRecords.lastCharges(listOf(subscription.id))[subscription.id]
        val now = clock.instant()
        SubscriptionsRecords.saveCharge(
            ChargeRecord(
                subscriptionId = subscription.id,
                dueOn = subscription.details.unpaidDay(last, today = subscription.details.dayAt(now)),
                status = ChargeStatuses.MISSED,
                problem = ChargeProblems.CARD_GONE,
                firstTriedAt = now.toEpochMilli(),
            ),
        )
        SubscriptionsRecords.update(
            subscription.copy(details = subscription.details.copy(cardId = null), chargeAt = null),
        )
    }
}

/** The day that was being tried, or else the first one without an answer yet: what was paid stays paid. */
private fun SubscriptionDetails.unpaidDay(last: ChargeRecord?, today: LocalDate): LocalDate = when {
    last == null -> nextOn(from = today)
    last.status == ChargeStatuses.FAILED -> last.dueOn
    else -> nextOn(from = maxOf(today, last.dueOn.plus(1, DateTimeUnit.DAY)))
}
