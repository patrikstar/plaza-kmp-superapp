package io.github.patrikstar.plaza.feature.tickets.ui.film

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.LabeledAmount
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCaption
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.fillScrollable
import io.github.patrikstar.plaza.core.designsystem.component.pullToRefresh
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.feature.tickets.presentation.DayItem
import io.github.patrikstar.plaza.feature.tickets.presentation.film.FilmIntent
import io.github.patrikstar.plaza.feature.tickets.presentation.film.FilmUiState
import io.github.patrikstar.plaza.feature.tickets.presentation.film.FilmViewModel
import io.github.patrikstar.plaza.feature.tickets.presentation.film.ShowingItem
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import io.github.patrikstar.plaza.feature.tickets.ui.DayChips
import io.github.patrikstar.plaza.feature.tickets.ui.FilmPoster
import io.github.patrikstar.plaza.feature.tickets.ui.PreviewTickets
import io.github.patrikstar.plaza.feature.tickets.ui.filmDescription
import io.github.patrikstar.plaza.feature.tickets.ui.filmFacts
import io.github.patrikstar.plaza.feature.tickets.ui.filmTitle
import io.github.patrikstar.plaza.feature.tickets.ui.resources.Res
import io.github.patrikstar.plaza.feature.tickets.ui.resources.film_hall
import io.github.patrikstar.plaza.feature.tickets.ui.resources.film_price_from
import io.github.patrikstar.plaza.feature.tickets.ui.resources.film_showings_empty
import io.github.patrikstar.plaza.feature.tickets.ui.resources.film_showings_loading
import io.github.patrikstar.plaza.feature.tickets.ui.resources.film_time_range
import io.github.patrikstar.plaza.feature.tickets.ui.resources.search_when
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_free
import io.github.patrikstar.plaza.feature.tickets.ui.resources.trains_choose_seats
import io.github.patrikstar.plaza.feature.tickets.ui.resources.trains_sold_out
import io.github.patrikstar.plaza.feature.tickets.ui.timeText
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun FilmRoute(
    route: TicketsRoute.Film,
    modifier: Modifier = Modifier,
    viewModel: FilmViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    FilmScreen(
        state = state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        refresh = viewModel.pullToRefresh(overlays, isEnabled = !state.isLoading),
    )
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun FilmScreen(
    state: FilmUiState,
    onIntent: (FilmIntent) -> Unit,
    modifier: Modifier = Modifier,
    refresh: PullToRefresh? = null,
) {
    val film = state.film
    PlazaScreenScaffold(
        title = film?.let { filmTitle(it) }.orEmpty(),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(FilmIntent.BackClicked) },
        refresh = refresh,
    ) { contentPadding ->
        if (film == null) return@PlazaScreenScaffold
        Column(
            modifier = Modifier.fillScrollable().padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.md)) {
                FilmPoster(film.poster, Modifier.width(PosterWidth))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
                    PlazaCaption(filmFacts(film))
                    Text(
                        text = filmDescription(film),
                        style = PlazaTheme.typography.body,
                        color = PlazaTheme.colors.textPrimary,
                    )
                }
            }
            SectionHeader(stringResource(Res.string.search_when))
            DayChips(state.days, state.epochDay) { onIntent(FilmIntent.DaySelected(it)) }
            when {
                state.isLoading -> LoadingPlaceholder(
                    stringResource(Res.string.film_showings_loading),
                    PaddingValues(),
                ) { repeat(2) { SkeletonCard(SkeletonRowLines) } }
                state.showings.isEmpty() -> PlazaCaption(
                    stringResource(Res.string.film_showings_empty),
                    Modifier.padding(PlazaSpacing.xxs),
                )
                else -> state.showings.forEach { showing ->
                    ShowingRow(showing) { onIntent(FilmIntent.ShowingClicked(showing.eventId)) }
                }
            }
        }
    }
}

@Composable
private fun ShowingRow(showing: ShowingItem, onClick: () -> Unit) {
    val price = showing.price
    val starts = timeText(showing.startsAt)
    PlazaListRow(
        title = showing.endsAt?.let { stringResource(Res.string.film_time_range, starts, timeText(it)) } ?: starts,
        subtitle = listOf(
            stringResource(Res.string.film_hall, showing.hall),
            if (price == null) {
                stringResource(Res.string.trains_sold_out)
            } else {
                pluralStringResource(Res.plurals.seats_free, showing.free, showing.free)
            },
        ).joinToString(" · "),
        onClick = if (price == null) null else onClick,
        onClickLabel = stringResource(Res.string.trains_choose_seats),
        trailing = price?.let {
            { LabeledAmount(stringResource(Res.string.film_price_from), it, AmountDirection.Neutral) }
        },
    )
}

private val PosterWidth = 128.dp

private val previewState = FilmUiState(
    film = PreviewTickets.films.first(),
    days = List(7) { DayItem(epochDay = 20_820L + it, daysLeft = it, date = DateUi(2027, 1, 1 + it)) },
    epochDay = 20_820,
    isLoading = false,
    showings = listOf(14 to 96, 17 to 0, 19 to 41).map { (hour, free) ->
        ShowingItem(
            eventId = "$hour",
            startsAt = PreviewTickets.showing.startsAt.copy(hour = hour),
            endsAt = PreviewTickets.showing.startsAt.copy(hour = hour + 2),
            hall = "1",
            price = if (free == 0) null else "₴ 200,00",
            free = free,
        )
    },
)

@Preview
@Composable
private fun FilmDarkPreview() {
    PlazaTheme(darkTheme = true) { FilmScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun FilmLightPreview() {
    PlazaTheme(darkTheme = false) { FilmScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun FilmEmptyPreview() {
    PlazaTheme(darkTheme = true) { FilmScreen(previewState.copy(showings = emptyList()), onIntent = {}) }
}

@Preview
@Composable
private fun FilmLoadingPreview() {
    PlazaTheme(darkTheme = true) { FilmScreen(previewState.copy(isLoading = true), onIntent = {}) }
}
