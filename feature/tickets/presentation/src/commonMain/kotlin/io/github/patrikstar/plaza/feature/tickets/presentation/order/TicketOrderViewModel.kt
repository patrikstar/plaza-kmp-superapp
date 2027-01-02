package io.github.patrikstar.plaza.feature.tickets.presentation.order

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.time.Now
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.tickets.domain.OrderId
import io.github.patrikstar.plaza.feature.tickets.domain.OrderStatus
import io.github.patrikstar.plaza.feature.tickets.domain.TicketOrder
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsErrorCodes
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsRepository
import io.github.patrikstar.plaza.feature.tickets.presentation.isComing
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import io.github.patrikstar.plaza.feature.tickets.presentation.toUi
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import org.koin.core.annotation.InjectedParam

/** The tickets of one order, which open without a connection, and giving them back (ADR-056). */
public class TicketOrderViewModel internal constructor(
    @InjectedParam private val route: TicketsRoute.Order,
    private val repository: TicketsRepository,
    private val moneyFormatter: MoneyFormatter,
    private val now: Now,
    private val navigator: Navigator,
) : MviViewModel<TicketOrderUiState, TicketOrderIntent, TicketOrderEffect>(TicketOrderUiState()) {

    private val id = OrderId(route.orderId)
    private var currencyCode = ""
    private var isRefunding = false

    init {
        flow {
            val orders = repository.observeKnownOrders()
            // Just paid, and only loading it has failed.
            if (orders.first().none { it.id == id }) repository.refresh().getOrThrow()
            emitAll(orders.map { all -> all.firstOrNull { it.id == id } })
        }.observeScreenContent(
            onBack = { navigator.back() },
            onValue = { order -> if (order == null) showNotFound() else show(order) },
        )
    }

    override suspend fun refreshContent(): Outcome<Unit> = repository.refresh()

    override fun onIntent(intent: TicketOrderIntent) {
        when (intent) {
            TicketOrderIntent.RefundClicked -> showDialog(TicketOrderDialog.ConfirmRefund(currentState.total))
            TicketOrderIntent.RefundConfirmed -> refund()
            TicketOrderIntent.BackClicked -> navigator.back()
        }
    }

    private fun show(order: TicketOrder) {
        currencyCode = order.total.currency.code
        val moment = now()
        reduce {
            copy(
                isLoading = false,
                event = order.event.toUi(),
                tickets = order.tickets.map { it.toUi(moneyFormatter) },
                total = moneyFormatter.formatAbsolute(order.total),
                status = when {
                    order.status == OrderStatus.Refunded -> TicketOrderStatusUi.Refunded
                    order.isComing(moment) -> TicketOrderStatusUi.Coming
                    else -> TicketOrderStatusUi.Past
                },
                canRefund = order.status == OrderStatus.Paid && order.event.startsAt > moment,
            )
        }
    }

    private fun refund() {
        if (isRefunding) return
        isRefunding = true
        launchWithLoading {
            try {
                repository.refund(id).onError { error ->
                    when (error.code) {
                        TicketsErrorCodes.EVENT_STARTED -> {
                            reduce { copy(canRefund = false) }
                            showDialog(TicketOrderDialog.TooLate)
                        }
                        TicketsErrorCodes.NO_ACCOUNT -> showDialog(TicketOrderDialog.NoAccount(currencyCode))
                        else -> showError(error)
                    }
                }
            } finally {
                isRefunding = false
            }
        }
    }
}
