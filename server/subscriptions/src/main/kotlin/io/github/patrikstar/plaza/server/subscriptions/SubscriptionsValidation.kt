package io.github.patrikstar.plaza.server.subscriptions

import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionCategories
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionPeriods
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionRequest
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsRules
import io.github.patrikstar.plaza.server.common.bankCurrency
import io.github.patrikstar.plaza.server.common.textError
import io.github.patrikstar.plaza.server.common.uuid
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.contract.FieldError
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import io.github.patrikstar.plaza.shared.kernel.Money
import java.time.DateTimeException
import java.time.ZoneId
import java.util.UUID
import kotlinx.datetime.LocalDate

/** What a user says about a subscription, checked; whether [serviceId] exists only the database knows. */
internal data class SubscriptionDetails(
    val name: String,
    val price: Money,
    val period: String,
    val firstOn: LocalDate,
    val timeZone: ZoneId,
    val category: String,
    val serviceId: String?,
    val cardId: UUID? = null,
)

internal fun SubscriptionRequest.validatedDetails(): SubscriptionDetails {
    val name = name.trim()
    val firstDay = LocalDate.parseOrNull(firstOn)?.takeIf { it.year in SubscriptionsRules.FIRST_YEARS }
    val zone = zoneOrNull(timeZone)
    val errors = listOfNotNull(
        textError(name, SubscriptionsRules.MAX_NAME_LENGTH)?.let { FieldError("name", it) },
        invalid("amountMinor") { amountMinor !in 1..SubscriptionsRules.MAX_AMOUNT_MINOR },
        invalid("currency") { currency !in SubscriptionsRules.CURRENCIES },
        invalid("period") { period !in SubscriptionPeriods.ALL },
        invalid("firstOn") { firstDay == null },
        invalid("timeZone") { zone == null },
        invalid("category") { category !in SubscriptionCategories.ALL },
    )
    if (errors.isNotEmpty() || firstDay == null || zone == null) throw validationFailed(errors)
    return SubscriptionDetails(
        name = name,
        price = Money(amountMinor, bankCurrency(currency)),
        period = period,
        firstOn = firstDay,
        timeZone = zone,
        category = category,
        serviceId = serviceId,
        cardId = cardId?.let(::uuid),
    )
}

internal fun invalid(field: String, isInvalid: () -> Boolean): FieldError? =
    FieldError(field, ValidationCodes.INVALID_FORMAT).takeIf { isInvalid() }

private fun LocalDate.Companion.parseOrNull(text: String): LocalDate? = try {
    parse(text)
} catch (_: IllegalArgumentException) {
    null
}

private fun zoneOrNull(id: String): ZoneId? = try {
    ZoneId.of(id)
} catch (_: DateTimeException) {
    null
}
