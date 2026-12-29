package io.github.patrikstar.plaza.feature.subscriptions.presentation.list

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.subscriptions.domain.CalculateTotals
import io.github.patrikstar.plaza.feature.subscriptions.domain.Subscription
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionTotals
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionsRepository
import io.github.patrikstar.plaza.feature.subscriptions.presentation.navigation.SubscriptionsRoute
import io.github.patrikstar.plaza.feature.subscriptions.presentation.toItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** What I pay for, what it adds up to, and what is next (ADR-052). */
public class SubscriptionListViewModel internal constructor(
    private val repository: SubscriptionsRepository,
    private val calculateTotals: CalculateTotals,
    private val moneyFormatter: MoneyFormatter,
    private val today: Today,
    private val navigator: Navigator,
) : MviViewModel<SubscriptionListUiState, SubscriptionListIntent, SubscriptionListEffect>(SubscriptionListUiState()) {

    private var counting: Job? = null

    init {
        repository.observeSubscriptions().observeScreenContent(
            onBack = { navigator.back() },
            onValue = ::show,
        )
    }

    override suspend fun refreshContent(): Outcome<Unit> = repository.refresh()

    override fun onIntent(intent: SubscriptionListIntent) {
        when (intent) {
            is SubscriptionListIntent.SubscriptionClicked ->
                navigator.navigate(SubscriptionsRoute.Form(subscriptionId = intent.id))
            SubscriptionListIntent.AddClicked -> navigator.navigate(SubscriptionsRoute.Services)
            SubscriptionListIntent.BackClicked -> navigator.back()
        }
    }

    private fun show(subscriptions: List<Subscription>) {
        val day = today()
        val (soon, later) = subscriptions.map { it.toItem(moneyFormatter, day) }
            .partition { it.problem != null || it.next.daysLeft <= SOON_DAYS }
        reduce { copy(isLoading = false, soon = soon.sortedBy { it.problem == null }, later = later) }

        counting?.cancel()
        counting = viewModelScope.launch {
            val totals = calculateTotals(subscriptions).toUi()
            reduce { copy(totals = totals) }
        }
    }

    private fun SubscriptionTotals.toUi() = TotalsUi(
        monthly = monthly.map(moneyFormatter::formatAbsolute),
        yearly = yearly.map(moneyFormatter::formatAbsolute),
        isConverted = isConverted,
    )

    private companion object {
        const val SOON_DAYS = 7
    }
}
