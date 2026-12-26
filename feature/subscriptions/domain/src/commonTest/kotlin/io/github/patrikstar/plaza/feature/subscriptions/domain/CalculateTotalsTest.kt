package io.github.patrikstar.plaza.feature.subscriptions.domain

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.settings.api.AppSettings
import io.github.patrikstar.plaza.feature.settings.api.AppSettingsSource
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class CalculateTotalsTest {
    private var isOffline = false
    private val calculate = CalculateTotals(
        rates = { from, to ->
            if (isOffline) {
                Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))
            } else {
                Outcome.Success(ExchangeRate.parse(from, to, "50"))
            }
        },
        settings = object : AppSettingsSource {
            override val settings = flowOf(AppSettings(defaultCurrency = Currency.UAH))
        },
    )

    @Test
    fun everyPeriodCountsForAMonthAndAYear() = runTest {
        val totals = calculate(
            listOf(
                subscription(10_00, BillingPeriod.Week),
                subscription(100_00, BillingPeriod.Month),
                subscription(300_00, BillingPeriod.Quarter),
                subscription(1_000_00, BillingPeriod.Year),
            ),
        )

        // 520 + 1200 + 1200 + 1000
        assertEquals(listOf(uah(3_920_00)), totals.yearly)
        assertEquals(listOf(uah(326_67)), totals.monthly)
        assertEquals(false, totals.isConverted)
    }

    @Test
    fun otherCurrenciesAreConverted() = runTest {
        val totals = calculate(
            listOf(subscription(100_00, BillingPeriod.Month), subscription(2_00, BillingPeriod.Month, Currency.EUR)),
        )

        assertEquals(SubscriptionTotals(listOf(uah(200_00)), listOf(uah(2_400_00)), isConverted = true), totals)
    }

    @Test
    fun withoutARateEveryCurrencyHasItsOwnTotal() = runTest {
        isOffline = true
        val totals = calculate(
            listOf(subscription(100_00, BillingPeriod.Month), subscription(2_00, BillingPeriod.Month, Currency.EUR)),
        )

        assertEquals(listOf(Money(2_00, Currency.EUR), uah(100_00)), totals.monthly)
        assertEquals(listOf(Money(24_00, Currency.EUR), uah(1_200_00)), totals.yearly)
        assertEquals(false, totals.isConverted)
    }

    @Test
    fun nothingCostsNothing() = runTest {
        assertEquals(listOf(uah(0)), calculate(emptyList()).monthly)
    }

    private fun uah(minor: Long) = Money(minor, Currency.UAH)

    private fun subscription(minor: Long, period: BillingPeriod, currency: Currency = Currency.UAH) = Subscription(
        id = SubscriptionId("$minor $period"),
        name = "Music",
        price = Money(minor, currency),
        period = period,
        firstOn = LocalDate(2026, 12, 1),
        nextOn = LocalDate(2027, 1, 1),
        category = SubscriptionCategory.Entertainment,
    )
}
