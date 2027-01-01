package io.github.patrikstar.plaza.feature.tickets.presentation.trains

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.toUi
import io.github.patrikstar.plaza.feature.tickets.domain.Offer
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsRepository
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import io.github.patrikstar.plaza.feature.tickets.presentation.toUi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.LocalDate
import org.koin.core.annotation.InjectedParam

/** The trains of one day between two cities (ADR-056). */
public class TrainsViewModel internal constructor(
    @InjectedParam private val route: TicketsRoute.Trains,
    private val repository: TicketsRepository,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<TrainsUiState, TrainsIntent, TrainsEffect>(TrainsUiState(LocalDate.parse(route.day).toUi())) {

    init {
        flow {
            val cities = repository.observeCities().first().associateBy { it.id }
            reduce { copy(from = cities[route.fromCityId]?.toUi(), to = cities[route.toCityId]?.toUi()) }
            emit(load())
        }.observeScreenContent(onBack = { navigator.back() }, onValue = ::show)
    }

    override suspend fun refreshContent(): Outcome<Unit> = outcomeOf { show(load()) }

    override fun onIntent(intent: TrainsIntent) {
        when (intent) {
            is TrainsIntent.TrainClicked -> navigator.navigate(TicketsRoute.Seats(intent.eventId))
            TrainsIntent.BackClicked -> navigator.back()
        }
    }

    private suspend fun load(): List<Offer> =
        repository.trains(route.fromCityId, route.toCityId, LocalDate.parse(route.day)).getOrThrow()

    private fun show(trains: List<Offer>) = reduce {
        copy(
            isLoading = false,
            trains = trains.map { offer ->
                TrainItem(
                    eventId = offer.event.id,
                    event = offer.event.toUi(),
                    classes = offer.classes.map {
                        ClassItem(it.seatClass.toUi(), moneyFormatter.formatAbsolute(it.price), it.free)
                    },
                )
            },
        )
    }
}
