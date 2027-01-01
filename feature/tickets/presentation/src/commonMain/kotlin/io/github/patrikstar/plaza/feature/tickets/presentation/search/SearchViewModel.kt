package io.github.patrikstar.plaza.feature.tickets.presentation.search

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.time.Now
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.toUi
import io.github.patrikstar.plaza.feature.tickets.domain.City
import io.github.patrikstar.plaza.feature.tickets.domain.OrderStatus
import io.github.patrikstar.plaza.feature.tickets.domain.TicketOrder
import io.github.patrikstar.plaza.feature.tickets.domain.TicketRules
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsRepository
import io.github.patrikstar.plaza.feature.tickets.presentation.isComing
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import io.github.patrikstar.plaza.feature.tickets.presentation.orders.toItem
import io.github.patrikstar.plaza.feature.tickets.presentation.secondsUntil
import io.github.patrikstar.plaza.feature.tickets.presentation.toUi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** Where to, and when (ADR-056). */
public class SearchViewModel internal constructor(
    private val repository: TicketsRepository,
    private val now: Now,
    private val navigator: Navigator,
) : MviViewModel<SearchUiState, SearchIntent, SearchEffect>(SearchUiState()) {

    private var cities = emptyList<City>()

    init {
        repository.observeCities().observeScreenContent(onBack = { navigator.back() }, onValue = ::showCities)
        observeHold().onEach { hold -> reduce { copy(hold = hold) } }.launchIn(viewModelScope)
        repository.observeKnownOrders().onEach(::showNext).launchIn(viewModelScope)
    }

    override fun onIntent(intent: SearchIntent) {
        when (intent) {
            is SearchIntent.FromSelected -> selectCities(from = intent.cityId, to = currentState.to?.id)
            is SearchIntent.ToSelected -> selectCities(from = currentState.from?.id, to = intent.cityId)
            SearchIntent.SwapClicked -> selectCities(from = currentState.to?.id, to = currentState.from?.id)
            is SearchIntent.DaySelected -> reduce { copy(epochDay = intent.epochDay) }
            SearchIntent.SearchClicked -> search()
            SearchIntent.HoldClicked ->
                currentState.hold?.let { navigator.navigate(TicketsRoute.Checkout(it.orderId)) }
            is SearchIntent.OrderClicked -> navigator.navigate(TicketsRoute.Order(intent.orderId))
            SearchIntent.MyTicketsClicked -> navigator.navigate(TicketsRoute.MyTickets)
            SearchIntent.BackClicked -> navigator.back()
        }
    }

    private fun showCities(cities: List<City>) {
        this.cities = cities
        reduce { copy(isLoading = false, cities = cities.map { it.toUi() }).withDays() }
    }

    /** The city that was on the other side goes to this one. */
    private fun selectCities(from: String?, to: String?) = reduce {
        val isSame = from != null && from == to
        val isFromNew = from != this.from?.id
        copy(
            from = cityOf(if (isSame && !isFromNew) this.to?.id else from),
            to = cityOf(if (isSame && isFromNew) this.from?.id else to),
        ).withDays()
    }

    private fun SearchUiState.cityOf(id: String?) = cities.firstOrNull { it.id == id }

    /** Midnight comes at another moment in another country, and while the screen is open. */
    private fun SearchUiState.withDays(): SearchUiState {
        val timeZone = this@SearchViewModel.cities.firstOrNull { it.id == from?.id }?.timeZone ?: deviceTimeZone()
        val today = now().toLocalDateTime(timeZone).date
        val days = (0..TicketRules.DAYS_AHEAD).map { dayItem(today, today.plus(it, DateTimeUnit.DAY)) }
        return copy(days = days, epochDay = days.firstOrNull { it.epochDay == epochDay }?.epochDay ?: days[0].epochDay)
    }

    private fun dayItem(today: LocalDate, day: LocalDate) =
        DayItem(day.toEpochDays(), daysLeft = today.daysUntil(day), date = day.toUi())

    private fun search() {
        reduce { withDays() }
        val from = currentState.from ?: return
        val to = currentState.to ?: return
        val day = LocalDate.fromEpochDays(currentState.epochDay ?: return)
        navigator.navigate(TicketsRoute.Trains(from.id, to.id, day.toString()))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeHold(): Flow<HoldItem?> = repository.observeHold().flatMapLatest { hold ->
        val payUntil = hold?.payUntil ?: return@flatMapLatest flowOf(null)
        secondsUntil(payUntil, now).map { left ->
            if (left > 0) HoldItem(hold.id.value, hold.event.toUi(), left) else null
        }
    }

    private fun showNext(orders: List<TicketOrder>) {
        val next = orders.filter {
            it.status == OrderStatus.Paid && it.isComing(now())
        }.minByOrNull { it.event.startsAt }
        reduce { copy(next = next?.toItem()) }
    }

    private fun deviceTimeZone(): TimeZone = TimeZoneContext.System.currentTimeZone()
}
