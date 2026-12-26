package io.github.patrikstar.plaza.feature.subscriptions.presentation

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.rates.api.ExchangeRateSource
import io.github.patrikstar.plaza.feature.subscriptions.domain.BillingPeriod
import io.github.patrikstar.plaza.feature.subscriptions.domain.CalculateTotals
import io.github.patrikstar.plaza.feature.subscriptions.domain.Charge
import io.github.patrikstar.plaza.feature.subscriptions.domain.ChargeProblem
import io.github.patrikstar.plaza.feature.subscriptions.domain.ChargeStatus
import io.github.patrikstar.plaza.feature.subscriptions.presentation.list.SubscriptionListIntent
import io.github.patrikstar.plaza.feature.subscriptions.presentation.list.SubscriptionListViewModel
import io.github.patrikstar.plaza.feature.subscriptions.presentation.list.TotalsUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.navigation.SubscriptionsBadge
import io.github.patrikstar.plaza.feature.subscriptions.presentation.navigation.SubscriptionsRoute
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class SubscriptionListViewModelTest : MainDispatcherTest() {
    private val repository = FakeSubscriptionsRepository(
        subscription("Today", inDays = 0),
        subscription("Week", inDays = 7, price = Money(2_00, Currency.EUR), service = netflix),
        subscription("Next", inDays = 8, period = BillingPeriod.Year),
    )
    private val navigator = Navigator(Home).apply { navigate(SubscriptionsRoute.List) }

    private fun viewModel(
        rates: ExchangeRateSource = ExchangeRateSource { from, to ->
            Outcome.Success(ExchangeRate.parse(from, to, "50"))
        },
    ) = SubscriptionListViewModel(
        repository,
        CalculateTotals(rates, FakeSettings()),
        PlainFormatter,
        fixedToday,
        navigator,
    )

    @Test
    fun whatIsPaidWithinAWeekIsSoon() {
        val state = viewModel().state.value

        assertEquals(listOf("Today", "Week"), state.soon.map { it.name })
        assertEquals(listOf("Next"), state.later.map { it.name })
        assertEquals(
            PaymentDayUi(daysLeft = 7, day = 2, month = 1, year = 2027, isThisYear = false),
            state.soon[1].next,
        )
        assertEquals(ServiceMarkUi("netflix", 0xE50914), state.soon[1].mark)
        // 1200 + 24 EUR at 50 + 100
        assertEquals(TotalsUi(listOf("UAH 208.33"), listOf("UAH 2500.00"), isConverted = true), state.totals)
    }

    @Test
    fun aFailedPaymentIsFirstAndCounted() = runTest {
        val failed = subscription("Failed", inDays = 25)
            .copy(cardId = "card", charge = Charge(today, ChargeStatus.Failed, ChargeProblem.NotEnoughMoney))
        repository.subscriptions.value += failed

        val first = viewModel().state.value.soon.first()
        assertEquals("Failed", first.name)
        assertEquals(ProblemUi(ProblemReasonUi.NotEnoughMoney, isRetried = true), first.problem)
        assertTrue(first.isPaidByCard)
        // And what is paid today.
        assertEquals(2, SubscriptionsBadge(repository, fixedToday).count.first())
    }

    @Test
    fun theListDoesNotWaitForTheRates() {
        val state = viewModel(rates = { _, _ -> awaitCancellation() }).state.value

        assertFalse(state.isLoading)
        assertNull(state.totals)
        assertEquals(2, state.soon.size)
    }

    @Test
    fun theLastOneRemovedLeavesItEmpty() {
        val viewModel = viewModel()
        repository.subscriptions.value = emptyList()

        assertTrue(viewModel.state.value.isEmpty)
    }

    @Test
    fun opensTheFormAndTheCatalogue() {
        val viewModel = viewModel()
        viewModel.onIntent(SubscriptionListIntent.SubscriptionClicked("Week"))
        assertEquals(SubscriptionsRoute.Form(subscriptionId = "Week"), navigator.current)

        viewModel.onIntent(SubscriptionListIntent.AddClicked)
        assertEquals(SubscriptionsRoute.Services, navigator.current)
    }

    @Test
    fun theIconCountsTodayAndTomorrow() = runTest {
        val repository = FakeSubscriptionsRepository(
            subscription("Today", inDays = 0),
            subscription("Tomorrow", inDays = 1),
            subscription("Later", inDays = 2),
        )
        SubscriptionsBadge(repository, fixedToday).count.test {
            assertEquals(2, awaitItem())
            repository.subscriptions.value = emptyList()
            assertEquals(0, awaitItem())
        }
    }
}
