package io.github.patrikstar.plaza.feature.tickets.presentation.checkout

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.time.Now
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.tickets.domain.ObservePayingCards
import io.github.patrikstar.plaza.feature.tickets.domain.OrderId
import io.github.patrikstar.plaza.feature.tickets.domain.PayingCard
import io.github.patrikstar.plaza.feature.tickets.domain.TicketOrder
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsErrorCodes
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsRepository
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import io.github.patrikstar.plaza.feature.tickets.presentation.secondsUntil
import io.github.patrikstar.plaza.feature.tickets.presentation.toUi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam

/** Paying for the seats I hold, while there is time (ADR-056). */
public class TicketCheckoutViewModel internal constructor(
    @InjectedParam private val route: TicketsRoute.Checkout,
    private val repository: TicketsRepository,
    observeCards: ObservePayingCards,
    private val moneyFormatter: MoneyFormatter,
    private val now: Now,
    private val navigator: Navigator,
) : MviViewModel<TicketCheckoutUiState, TicketCheckoutIntent, TicketCheckoutEffect>(TicketCheckoutUiState()) {

    private val id = OrderId(route.orderId)
    private var countdown: Job? = null
    private var isWorking = false
    private var isHeld = true

    /** Paid or given up: the hold goes away because of it, maybe after the answer. */
    private var isDone = false

    init {
        @OptIn(ExperimentalCoroutinesApi::class)
        repository.observeHold().flatMapLatest { hold ->
            if (hold?.id == id) observeCards(hold.total.currency).map { Held(hold, it) } else flowOf(null)
        }.observeScreenContent(
            onBack = { navigator.back() },
            onValue = { held ->
                isHeld = held != null
                if (held != null) {
                    show(held)
                } else if (!isWorking && !isDone) {
                    leaveWithoutHold()
                }
            },
        )
    }

    override fun onIntent(intent: TicketCheckoutIntent) {
        when (intent) {
            is TicketCheckoutIntent.CardSelected -> reduce { copy(cardId = intent.cardId) }
            TicketCheckoutIntent.PayClicked -> pay()
            TicketCheckoutIntent.BackClicked -> showDialog(TicketCheckoutDialog.ConfirmLeave)
            TicketCheckoutIntent.LeaveConfirmed -> giveUp()
            TicketCheckoutIntent.TimeOverConfirmed -> navigator.back()
        }
    }

    private fun show(held: Held) {
        val (order, cards) = held
        reduce {
            copy(
                isLoading = false,
                event = order.event.toUi(),
                tickets = order.tickets.map { it.toUi(moneyFormatter) },
                total = moneyFormatter.formatAbsolute(order.total),
                currencyCode = order.total.currency.code,
                cards = cards.map { PayingCardItem(it.id, it.number, it.name) },
                cardId = (cards.firstOrNull { it.id == cardId } ?: cards.firstOrNull())?.id,
            )
        }
        countdown?.cancel()
        countdown = secondsUntil(order.payUntil ?: return, now)
            .onEach { left ->
                reduce { copy(secondsLeft = left) }
                if (left == 0 && !isWorking) showTimeOver()
            }
            .launchIn(viewModelScope)
    }

    private fun pay() {
        val cardId = currentState.cardId ?: return
        work(request = { repository.pay(id, cardId) }) { outcome ->
            outcome.onSuccess { openOrder() }.onError { error ->
                when (error.code) {
                    TicketsErrorCodes.HOLD_OVER -> showTimeOver()
                    TicketsErrorCodes.NOT_ENOUGH_MONEY -> showDialog(TicketCheckoutDialog.NotEnoughMoney)
                    TicketsErrorCodes.CARD_FROZEN -> showDialog(TicketCheckoutDialog.CardFrozen)
                    TicketsErrorCodes.CARD_UNUSABLE -> showDialog(TicketCheckoutDialog.CardUnusable)
                    else -> {
                        showError(error)
                        checkHold()
                    }
                }
            }
        }
    }

    /** Without a connection the seats become free by themselves when the time is over. */
    private fun giveUp() = work(request = { repository.giveUp(id) }) { outcome ->
        val isPaid = outcome is Outcome.Failure && outcome.error.code == TicketsErrorCodes.ALREADY_PAID
        if (isPaid) {
            openOrder()
        } else {
            finish()
            navigator.back()
        }
    }

    private fun work(request: suspend () -> Outcome<Unit>, onAnswer: (Outcome<Unit>) -> Unit) {
        if (isWorking) return
        isWorking = true
        launchWithLoading {
            val outcome = try {
                request()
            } finally {
                isWorking = false
            }
            onAnswer(outcome)
        }
    }

    /** What happened to the hold while a request was on its way. */
    private fun checkHold() {
        if (!isHeld) {
            leaveWithoutHold()
        } else if (currentState.secondsLeft == 0) {
            showTimeOver()
        }
    }

    /** It is paid when only the answer to a payment was lost. */
    private fun leaveWithoutHold() {
        viewModelScope.launch {
            val isPaid = repository.observeKnownOrders().first().any { it.id == id }
            if (isPaid) openOrder() else showTimeOver()
        }
    }

    private fun showTimeOver() {
        countdown?.cancel()
        dismiss<TicketCheckoutDialog.ConfirmLeave>()
        showDialog(TicketCheckoutDialog.TimeOver)
    }

    /** Back leads to the search: this train is done. */
    private fun openOrder() {
        finish()
        navigator.navigate(TicketsRoute.Search)
        navigator.navigate(TicketsRoute.Order(id.value))
    }

    private fun finish() {
        isDone = true
        countdown?.cancel()
    }

    private data class Held(val order: TicketOrder, val cards: List<PayingCard>)
}
