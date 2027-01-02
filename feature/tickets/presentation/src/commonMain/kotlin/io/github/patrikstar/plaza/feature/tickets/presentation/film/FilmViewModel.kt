package io.github.patrikstar.plaza.feature.tickets.presentation.film

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.common.time.Now
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.tickets.domain.Film
import io.github.patrikstar.plaza.feature.tickets.domain.Offer
import io.github.patrikstar.plaza.feature.tickets.domain.TicketRules
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsRepository
import io.github.patrikstar.plaza.feature.tickets.presentation.daysFrom
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import io.github.patrikstar.plaza.feature.tickets.presentation.toUi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.LocalDate
import org.koin.core.annotation.InjectedParam

/** A film and its showings on one day (ADR-056, Amendment 1). */
public class FilmViewModel internal constructor(
    @InjectedParam private val route: TicketsRoute.Film,
    private val repository: TicketsRepository,
    private val moneyFormatter: MoneyFormatter,
    private val now: Now,
    private val navigator: Navigator,
) : MviViewModel<FilmUiState, FilmIntent, FilmEffect>(FilmUiState()) {

    private val film: Film? = repository.findFilm(route.filmId)

    init {
        if (film == null) {
            flowOf(Unit).observeScreenContent(onBack = { navigator.back() }, onValue = { showNotFound() })
        } else {
            val days = daysFrom(now(), film.timeZone, TicketRules.CINEMA_DAYS)
            val shown = film.toUi()
            reduce { copy(film = shown, days = days) }
            select(days.first().epochDay)
        }
    }

    override suspend fun refreshContent(): Outcome<Unit> = outcomeOf {
        val epochDay = currentState.epochDay ?: return@outcomeOf
        show(epochDay, load(epochDay))
    }

    override fun onIntent(intent: FilmIntent) {
        when (intent) {
            is FilmIntent.DaySelected -> if (intent.epochDay != currentState.epochDay) select(intent.epochDay)
            is FilmIntent.ShowingClicked -> navigator.navigate(TicketsRoute.Seats(intent.eventId))
            FilmIntent.BackClicked -> navigator.back()
        }
    }

    private fun select(epochDay: Long) {
        reduce { copy(epochDay = epochDay, isLoading = true, showings = emptyList()) }
        flow { emit(load(epochDay)) }
            .observeScreenContent(onBack = { navigator.back() }, onValue = { show(epochDay, it) })
    }

    private suspend fun load(epochDay: Long): List<Offer> =
        repository.showings(route.filmId, LocalDate.fromEpochDays(epochDay)).getOrThrow()

    /** Another day may have been chosen while this one was being refreshed. */
    private fun show(epochDay: Long, showings: List<Offer>) = reduce {
        if (epochDay != this.epochDay) return@reduce this
        copy(isLoading = false, showings = showings.map { it.toItem() })
    }

    private fun Offer.toItem(): ShowingItem {
        val event = event.toUi()
        return ShowingItem(
            eventId = this.event.id,
            startsAt = event.startsAt,
            endsAt = event.film?.endsAt,
            hall = event.film?.hall.orEmpty(),
            price = classes.firstOrNull { it.free > 0 }?.let { moneyFormatter.formatAbsolute(it.price) },
            free = classes.sumOf { it.free },
        )
    }
}
