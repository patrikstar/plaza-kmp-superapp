package io.github.patrikstar.plaza.feature.subscriptions.presentation

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.settings.api.AppSettings
import io.github.patrikstar.plaza.feature.settings.api.AppSettingsSource
import io.github.patrikstar.plaza.feature.subscriptions.domain.BillingPeriod
import io.github.patrikstar.plaza.feature.subscriptions.domain.Subscription
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionCategory
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionDraft
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionId
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionService
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionsRepository
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

internal data object Home : Route

internal val today = LocalDate(2026, 12, 26)
internal val fixedToday = Today { today }

internal val netflix = SubscriptionService("netflix", "Netflix", SubscriptionCategory.Entertainment, 0xE50914)
internal val strava = SubscriptionService("strava", "Strava", SubscriptionCategory.Health, 0xFC4C02)

internal fun uah(minor: Long) = Money(minor, Currency.UAH)

internal fun subscription(
    name: String,
    inDays: Int,
    price: Money = uah(100_00),
    period: BillingPeriod = BillingPeriod.Month,
    service: SubscriptionService? = null,
): Subscription {
    val day = today.plus(inDays, DateTimeUnit.DAY)
    return Subscription(SubscriptionId(name), name, price, period, day, day, SubscriptionCategory.Other, service)
}

internal object PlainFormatter : MoneyFormatter {
    override fun formatAbsolute(money: Money) =
        "${money.currency.code} ${money.amountMinor / 100}.${(money.amountMinor % 100).toString().padStart(2, '0')}"
}

internal class FakeSettings(currency: Currency = Currency.UAH) : AppSettingsSource {
    override val settings = flowOf(AppSettings(defaultCurrency = currency))
}

/** With an [error] every change fails. */
internal class FakeSubscriptionsRepository(vararg subscriptions: Subscription) : SubscriptionsRepository {
    val subscriptions = MutableStateFlow(subscriptions.toList())
    val saved = mutableListOf<Pair<SubscriptionId, SubscriptionDraft>>()
    val removed = mutableListOf<SubscriptionId>()
    var error: AppError? = null

    override fun observeSubscriptions(): Flow<List<Subscription>> = subscriptions

    override fun observeKnown(): Flow<List<Subscription>> = subscriptions

    override fun observeServices(): Flow<List<SubscriptionService>> = flowOf(listOf(netflix, strava))

    override suspend fun save(id: SubscriptionId, draft: SubscriptionDraft): Outcome<Unit> {
        saved += id to draft
        return answer()
    }

    override suspend fun remove(id: SubscriptionId): Outcome<Unit> {
        removed += id
        return answer()
    }

    private fun answer(): Outcome<Unit> = error?.let { Outcome.Failure(it) } ?: Outcome.Success(Unit)
}
