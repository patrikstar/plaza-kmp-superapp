package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.subscriptions.contract.BillingSchedule
import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeProblems
import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeStatuses
import io.github.patrikstar.plaza.feature.subscriptions.contract.ServicesResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionCategories
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionPeriods
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionRequest
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsApiErrorCodes
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsSignal
import io.ktor.http.HttpMethod
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * What the demo's user pays for again and again, as in `server/subscriptions` (ADR-052). One is always due tomorrow and one
 * has lost its card, so the icon has a number.
 */
internal class DemoSubscriptions(
    private val today: LocalDate,
    private val accounts: DemoAccounts,
    private val happen: Happen,
) {
    private val subscriptions = story(today).associateByTo(LinkedHashMap()) { it.id }

    init {
        accounts.onCardsClosed = ::turnOffPaying
    }

    fun answer(request: DemoRequest): DemoAnswer {
        val id = request.path.getOrNull(2)
        return when {
            id == null ->
                DemoAnswer.ok(SubscriptionsResponse.serializer(), SubscriptionsResponse(subscriptions.values.toList()))
            id == "services" -> DemoAnswer.ok(ServicesResponse.serializer(), ServicesResponse(demoServices))
            request.method == HttpMethod.Put -> save(id, request.read(SubscriptionRequest.serializer()))
            request.method == HttpMethod.Delete -> {
                subscriptions.remove(id)
                tellTheApp()
            }
            else -> DemoAnswer.notFound
        }
    }

    private fun save(id: String, request: SubscriptionRequest): DemoAnswer {
        val cardId = request.cardId
        if (cardId != null) {
            val account = accounts.findCard(cardId)?.let { accounts.findOpen(it.accountId) }
            if (account?.currency != request.currency) {
                return conflict(SubscriptionsApiErrorCodes.CARD_UNUSABLE)
            }
        }
        val paid = subscriptions[id]?.charge?.takeIf { it.status == ChargeStatuses.PAID }
        subscriptions[id] = request.toResponse(id, paid)
        if (cardId != null) {
            happen {
                delay(CHARGE_DELAY)
                step {
                    chargeToday(id)
                    SubscriptionsSignal.CHANGED
                }
            }
        }
        return tellTheApp()
    }

    /** The demo is too short for another day to come. */
    private fun chargeToday(id: String) {
        val subscription = subscriptions[id] ?: return
        val card = subscription.cardId?.let(accounts::findCard) ?: return
        val isDue = BillingSchedule.nextOn(LocalDate.parse(subscription.firstOn), subscription.period, today) == today
        val isPaid = subscription.charge?.dueOn == today.toString()
        if (!isDue || isPaid) return
        val balance = accounts.findOpen(card.accountId)?.balanceMinor ?: 0
        val problem = when {
            card.isFrozen -> ChargeProblems.CARD_FROZEN
            balance < subscription.amountMinor -> ChargeProblems.NOT_ENOUGH_MONEY
            else -> null
        }
        if (problem == null) {
            accounts.add(
                accountId = card.accountId,
                amountMinor = -subscription.amountMinor,
                kind = TransactionKinds.CARD_PAYMENT,
                title = subscription.name,
                card = card,
                categoryKey = subscription.category,
            )
        }
        val status = if (problem == null) ChargeStatuses.PAID else ChargeStatuses.FAILED
        subscriptions[id] = subscription.copy(charge = ChargeResponse(today.toString(), status, problem))
    }

    /** Asks for another card before the payment day, as the server does. */
    private fun turnOffPaying(cardIds: Set<String>) {
        val paid = subscriptions.values.filter { it.cardId in cardIds }
        if (paid.isEmpty()) return
        paid.forEach { subscription ->
            val isPaidToday = subscription.charge == ChargeResponse(today.toString(), ChargeStatuses.PAID)
            val from = if (isPaidToday) today.plus(1, DateTimeUnit.DAY) else today
            val day = BillingSchedule.nextOn(LocalDate.parse(subscription.firstOn), subscription.period, from) ?: today
            val charge = ChargeResponse(day.toString(), ChargeStatuses.MISSED, ChargeProblems.CARD_GONE)
            subscriptions[subscription.id] = subscription.copy(cardId = null, charge = charge)
        }
        tellTheApp()
    }

    private fun tellTheApp(): DemoAnswer {
        happen { step { SubscriptionsSignal.CHANGED } }
        return DemoAnswer.done
    }

    private companion object {
        val CHARGE_DELAY = 2.seconds
    }
}

/** The form has already checked it. */
private fun SubscriptionRequest.toResponse(id: String, charge: ChargeResponse?) = SubscriptionResponse(
    id = id,
    name = name,
    amountMinor = amountMinor,
    currency = currency,
    period = period,
    firstOn = firstOn,
    category = category,
    serviceId = serviceId,
    cardId = cardId,
    charge = charge,
)

private fun story(today: LocalDate) = listOf(
    ofService("netflix", 9_99, "EUR", firstOn = today.plus(1, DateTimeUnit.DAY).minus(1, DateTimeUnit.YEAR))
        .copy(cardId = "${demoAccountId(EUROS)}-card"),
    SubscriptionResponse(
        id = "demo-gym",
        name = "Gym",
        amountMinor = 950_00,
        currency = "UAH",
        period = SubscriptionPeriods.MONTH,
        firstOn = today.plus(5, DateTimeUnit.DAY).toString(),
        category = SubscriptionCategories.HEALTH,
    ),
    ofService("spotify", 4_99, "USD", firstOn = today.plus(12, DateTimeUnit.DAY)),
    ofService("kyivstar", 300_00, "UAH", firstOn = today.minus(2, DateTimeUnit.DAY)).copy(
        charge = ChargeResponse(
            dueOn = today.minus(2, DateTimeUnit.DAY).toString(),
            status = ChargeStatuses.MISSED,
            problem = ChargeProblems.CARD_GONE,
        ),
    ),
    ofService(
        "duolingo",
        2_399_00,
        "UAH",
        firstOn = today.plus(70, DateTimeUnit.DAY),
        period = SubscriptionPeriods.YEAR,
    ),
)

private fun ofService(
    serviceId: String,
    amountMinor: Long,
    currency: String,
    firstOn: LocalDate,
    period: String = SubscriptionPeriods.MONTH,
): SubscriptionResponse {
    val service = demoServices.first { it.id == serviceId }
    return SubscriptionResponse(
        id = "demo-$serviceId",
        name = service.name,
        amountMinor = amountMinor,
        currency = currency,
        period = period,
        firstOn = firstOn.toString(),
        category = service.category,
        serviceId = serviceId,
    )
}
