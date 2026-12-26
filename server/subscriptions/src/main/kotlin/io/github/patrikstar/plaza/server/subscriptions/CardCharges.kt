package io.github.patrikstar.plaza.server.subscriptions

import io.github.patrikstar.plaza.feature.subscriptions.contract.BillingSchedule
import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeProblems
import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeStatuses
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsSignal
import io.github.patrikstar.plaza.server.common.EntryCard
import io.github.patrikstar.plaza.server.common.EntryKind
import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.LedgerEntry
import io.github.patrikstar.plaza.server.common.LedgerWriter
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.tryNow
import java.time.Clock
import java.util.UUID
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import org.slf4j.LoggerFactory

/**
 * Pays for subscriptions from their cards when the day comes (ADR-052). The payment and the note that this day is paid
 * are written in one transaction, so neither a crash nor a second server can pay twice.
 */
internal class CardCharges(
    private val store: SubscriptionsStore,
    private val ledger: Ledger,
    private val live: LiveConnections,
    private val clock: Clock,
) {
    suspend fun chargeDue() = store.transaction { dueForCharge(clock.millis(), AT_ONCE) }.forEach { id ->
        // One that can't be charged doesn't hold back the others.
        tryNow(logger, "The subscription $id waits to be charged") { charge(id) }
    }

    private suspend fun charge(id: UUID) {
        val (owner, changedOwners) = store.transaction {
            val owner = ownerOf(id) ?: return@transaction null
            // The money is locked first, then the subscription.
            owner to ledger.change(setOf(owner)) { lock(id)?.let { chargeLocked(it, writer = this) } }
        } ?: return
        ledger.announce(changedOwners)
        live.send(owner, SubscriptionsSignal.CHANGED)
    }

    private fun SubscriptionsRecords.chargeLocked(subscription: SubscriptionRecord, writer: LedgerWriter) {
        val now = clock.instant()
        // Another server was faster, or the user has just changed it.
        if (subscription.chargeAt == null || subscription.chargeAt > now.toEpochMilli()) return
        val details = subscription.details
        // Only the latest day, however long the server was away.
        val dueOn = BillingSchedule.lastOn(details.firstOn, details.period, until = details.dayAt(now)) ?: return
        val known = lastCharges(listOf(subscription.id))[subscription.id]?.takeIf { it.dueOn == dueOn }
        val isDone = known != null && known.status != ChargeStatuses.FAILED
        if (isDone) return update(subscription.waitingAfter(dueOn))

        val problem = pay(details, writer)
        val firstTriedAt = known?.firstTriedAt ?: now.toEpochMilli()
        val isGivenUp = problem == ChargeProblems.CARD_GONE ||
            now.toEpochMilli() - firstTriedAt >= RETRIED_FOR.inWholeMilliseconds
        val status = when {
            problem == null -> ChargeStatuses.PAID
            isGivenUp -> ChargeStatuses.MISSED
            else -> ChargeStatuses.FAILED
        }
        saveCharge(ChargeRecord(subscription.id, dueOn, status, problem, firstTriedAt))
        update(
            when {
                problem == ChargeProblems.CARD_GONE ->
                    subscription.copy(details = details.copy(cardId = null), chargeAt = null)
                status == ChargeStatuses.FAILED ->
                    subscription.copy(chargeAt = now.toEpochMilli() + RETRY_PERIOD.inWholeMilliseconds)
                else -> subscription.waitingAfter(dueOn)
            },
        )
    }

    /** One of [ChargeProblems]; `null` when it is paid. */
    private fun pay(details: SubscriptionDetails, writer: LedgerWriter): String? {
        val card = details.cardId?.let(ledger::findCard) ?: return ChargeProblems.CARD_GONE
        val price = details.price.amountMinor
        if (card.isFrozen) return ChargeProblems.CARD_FROZEN
        if (writer.balance(card.account) < price) return ChargeProblems.NOT_ENOUGH_MONEY
        val line = LedgerEntry(
            amountMinor = -price,
            kind = EntryKind.CardPayment,
            title = details.name,
            card = EntryCard(card.id, details.category),
        )
        writer.add(card.account, line)
        return null
    }

    private fun SubscriptionRecord.waitingAfter(dueOn: LocalDate): SubscriptionRecord =
        copy(chargeAt = details.dayBegins(details.nextOn(from = dueOn.plus(1, DateTimeUnit.DAY))))

    private companion object {
        const val AT_ONCE = 100
        val RETRY_PERIOD = 1.hours
        val RETRIED_FOR = 3.days
    }
}

/** What is due is in the database, so a restart loses nothing, and several servers can do this at once. */
internal suspend fun chargeCards(charges: CardCharges) {
    while (true) {
        tryNow(logger, "Subscriptions wait for the next try") { charges.chargeDue() }
        delay(PERIOD)
    }
}

private val PERIOD = 1.seconds
private val logger = LoggerFactory.getLogger("io.github.patrikstar.plaza.server.subscriptions.CardCharges")
