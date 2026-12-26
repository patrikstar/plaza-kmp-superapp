package io.github.patrikstar.plaza.feature.subscriptions.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.flatMap
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.common.usecase.SuspendUseCase
import io.github.patrikstar.plaza.feature.rates.api.ExchangeRateSource
import io.github.patrikstar.plaza.feature.settings.api.AppSettingsSource
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.first

/**
 * What subscriptions cost, every period converted to that length.
 *
 * @property monthly one amount, or one for each currency when there was no rate; never empty. [yearly] has the same order.
 * @property isConverted some of it was in another currency: at today's rate, so not exact.
 */
public data class SubscriptionTotals(
    val monthly: List<Money>,
    val yearly: List<Money>,
    val isConverted: Boolean,
)

/** [SubscriptionTotals] in the default currency from Settings (ADR-052). */
public class CalculateTotals(
    private val rates: ExchangeRateSource,
    private val settings: AppSettingsSource,
) : SuspendUseCase<List<Subscription>, SubscriptionTotals> {

    override suspend fun invoke(params: List<Subscription>): SubscriptionTotals {
        val target = settings.settings.first().defaultCurrency
        val yearly = params.groupBy { it.price.currency }.map { (currency, subscriptions) ->
            Money(subscriptions.sumOf { it.price.amountMinor * it.period.perYear }, currency)
        }
        val converted = convert(yearly, target)
        return totals(
            yearly = converted?.let(::listOf) ?: yearly.sortedBy { it.currency.code },
            isConverted = converted != null && yearly.any { it.currency != target },
        )
    }

    /** `null` without a rate for one of them: a sum of only the others would be wrong. */
    private suspend fun convert(amounts: List<Money>, target: Currency): Money? {
        var sum = Money.zero(target)
        for (amount in amounts) {
            sum += if (amount.currency == target) {
                amount
            } else {
                val converted = rates.rate(amount.currency, target).flatMap { outcomeOf { it.convert(amount) } }
                (converted as? Outcome.Success)?.value ?: return null
            }
        }
        return sum
    }

    private fun totals(yearly: List<Money>, isConverted: Boolean) = SubscriptionTotals(
        monthly = yearly.map { Money((it.amountMinor + MONTHS / 2) / MONTHS, it.currency) },
        yearly = yearly,
        isConverted = isConverted,
    )

    private companion object {
        const val MONTHS = 12
    }
}
