package io.github.patrikstar.plaza.feature.tickets.presentation.orders

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.time.Now
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.tickets.domain.OrderStatus
import io.github.patrikstar.plaza.feature.tickets.domain.TicketOrder
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsRepository
import io.github.patrikstar.plaza.feature.tickets.presentation.isComing
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute

/** What I bought, also without a connection (ADR-056). */
public class MyTicketsViewModel internal constructor(
    private val repository: TicketsRepository,
    private val now: Now,
    private val navigator: Navigator,
) : MviViewModel<MyTicketsUiState, MyTicketsIntent, MyTicketsEffect>(MyTicketsUiState()) {

    init {
        repository.observeOrders().observeScreenContent(onBack = { navigator.back() }, onValue = ::show)
    }

    override suspend fun refreshContent(): Outcome<Unit> = repository.refresh()

    override fun onIntent(intent: MyTicketsIntent) {
        when (intent) {
            is MyTicketsIntent.OrderClicked -> navigator.navigate(TicketsRoute.Order(intent.orderId))
            MyTicketsIntent.BackClicked -> navigator.back()
        }
    }

    private fun show(orders: List<TicketOrder>) {
        val moment = now()
        val (coming, past) = orders.sortedBy { it.event.startsAt }
            .partition { it.status == OrderStatus.Paid && it.isComing(moment) }
        reduce {
            copy(
                isLoading = false,
                coming = coming.map { it.toItem() },
                past = past.asReversed().map { it.toItem() },
            )
        }
    }
}
