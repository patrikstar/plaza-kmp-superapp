package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.subscriptions.contract.ServicesResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionCategories
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionPeriods
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionRequest
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsSignal
import io.ktor.http.HttpMethod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** What the demo's user pays for again and again (ADR-052). @param today one is always due tomorrow, so the icon has a number. */
internal class DemoSubscriptions(today: LocalDate, private val happen: Happen) {
    private val subscriptions = story(today).associateByTo(LinkedHashMap()) { it.id }

    fun answer(request: DemoRequest): DemoAnswer {
        val id = request.path.getOrNull(2)
        return when {
            id == null ->
                DemoAnswer.ok(SubscriptionsResponse.serializer(), SubscriptionsResponse(subscriptions.values.toList()))
            id == "services" -> DemoAnswer.ok(ServicesResponse.serializer(), ServicesResponse(demoServices))
            request.method == HttpMethod.Put -> changed {
                subscriptions[id] = request.read(SubscriptionRequest.serializer()).toResponse(id)
            }
            request.method == HttpMethod.Delete -> changed { subscriptions.remove(id) }
            else -> DemoAnswer.notFound
        }
    }

    private fun changed(change: () -> Unit): DemoAnswer {
        change()
        happen { step { SubscriptionsSignal.CHANGED } }
        return DemoAnswer.done
    }
}

/** The form has already checked it. */
private fun SubscriptionRequest.toResponse(id: String) = SubscriptionResponse(
    id = id,
    name = name,
    amountMinor = amountMinor,
    currency = currency,
    period = period,
    firstOn = firstOn,
    category = category,
    serviceId = serviceId,
)

private fun story(today: LocalDate) = listOf(
    ofService("netflix", 9_99, "EUR", firstOn = today.plus(1, DateTimeUnit.DAY).minus(1, DateTimeUnit.YEAR)),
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
    ofService("kyivstar", 300_00, "UAH", firstOn = today.plus(19, DateTimeUnit.DAY)),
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
