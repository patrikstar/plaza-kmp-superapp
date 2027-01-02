package io.github.patrikstar.plaza.feature.tickets.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCaption
import io.github.patrikstar.plaza.core.designsystem.component.PlazaChipRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaOptionRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaRoundButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaRowGroup
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.PlazaValueRow
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.fillScrollable
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.designsystem.window.PlazaModalSheet
import io.github.patrikstar.plaza.core.designsystem.window.rememberHideThen
import io.github.patrikstar.plaza.core.designsystem.window.rememberPlazaSheetState
import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.feature.tickets.presentation.CityUi
import io.github.patrikstar.plaza.feature.tickets.presentation.DayItem
import io.github.patrikstar.plaza.feature.tickets.presentation.FilmUi
import io.github.patrikstar.plaza.feature.tickets.presentation.orders.TicketOrderItem
import io.github.patrikstar.plaza.feature.tickets.presentation.search.HoldItem
import io.github.patrikstar.plaza.feature.tickets.presentation.search.SearchIntent
import io.github.patrikstar.plaza.feature.tickets.presentation.search.SearchUiState
import io.github.patrikstar.plaza.feature.tickets.presentation.search.SearchViewModel
import io.github.patrikstar.plaza.feature.tickets.presentation.search.TicketKindUi
import io.github.patrikstar.plaza.feature.tickets.ui.DayChips
import io.github.patrikstar.plaza.feature.tickets.ui.FilmPoster
import io.github.patrikstar.plaza.feature.tickets.ui.OrderRow
import io.github.patrikstar.plaza.feature.tickets.ui.PreviewTickets
import io.github.patrikstar.plaza.feature.tickets.ui.cityName
import io.github.patrikstar.plaza.feature.tickets.ui.countdownText
import io.github.patrikstar.plaza.feature.tickets.ui.eventTitle
import io.github.patrikstar.plaza.feature.tickets.ui.filmFacts
import io.github.patrikstar.plaza.feature.tickets.ui.filmTitle
import io.github.patrikstar.plaza.feature.tickets.ui.resources.Res
import io.github.patrikstar.plaza.feature.tickets.ui.resources.films_loading
import io.github.patrikstar.plaza.feature.tickets.ui.resources.films_note
import io.github.patrikstar.plaza.feature.tickets.ui.resources.films_open
import io.github.patrikstar.plaza.feature.tickets.ui.resources.hold_pay
import io.github.patrikstar.plaza.feature.tickets.ui.resources.hold_title
import io.github.patrikstar.plaza.feature.tickets.ui.resources.ic_swap
import io.github.patrikstar.plaza.feature.tickets.ui.resources.kind_cinema
import io.github.patrikstar.plaza.feature.tickets.ui.resources.kind_trains
import io.github.patrikstar.plaza.feature.tickets.ui.resources.search_choose_city
import io.github.patrikstar.plaza.feature.tickets.ui.resources.search_find
import io.github.patrikstar.plaza.feature.tickets.ui.resources.search_from
import io.github.patrikstar.plaza.feature.tickets.ui.resources.search_loading
import io.github.patrikstar.plaza.feature.tickets.ui.resources.search_my_tickets
import io.github.patrikstar.plaza.feature.tickets.ui.resources.search_next
import io.github.patrikstar.plaza.feature.tickets.ui.resources.search_note
import io.github.patrikstar.plaza.feature.tickets.ui.resources.search_swap
import io.github.patrikstar.plaza.feature.tickets.ui.resources.search_to
import io.github.patrikstar.plaza.feature.tickets.ui.resources.search_when
import io.github.patrikstar.plaza.feature.tickets.ui.resources.tickets_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun SearchRoute(
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    SearchScreen(state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun SearchScreen(
    state: SearchUiState,
    onIntent: (SearchIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.tickets_title),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(SearchIntent.BackClicked) },
        actionBar = if (state.isLoading) null else ({ MainAction(state, Modifier.weight(1f), onIntent) }),
    ) { contentPadding ->
        Column(
            modifier = Modifier.fillScrollable().padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        ) {
            Kinds(state.kind, onIntent)
            when {
                state.isLoading -> Loading(state.kind)
                state.kind == TicketKindUi.Trains -> Trains(state, onIntent)
                else -> Films(state, onIntent)
            }
        }
    }
}

/** My tickets are at the end of the trains, but the films would push them too far down. */
@Composable
private fun MainAction(state: SearchUiState, modifier: Modifier, onIntent: (SearchIntent) -> Unit) {
    when (state.kind) {
        TicketKindUi.Trains -> PlazaButton(
            text = stringResource(Res.string.search_find),
            onClick = { onIntent(SearchIntent.SearchClicked) },
            modifier = modifier,
            enabled = state.canSearch,
        )
        TicketKindUi.Cinema -> MyTicketsButton(modifier, onIntent)
    }
}

@Composable
private fun Kinds(selected: TicketKindUi, onIntent: (SearchIntent) -> Unit) {
    PlazaChipRow(Modifier.selectableGroup()) {
        TicketKindUi.entries.forEach { kind ->
            val text = when (kind) {
                TicketKindUi.Trains -> Res.string.kind_trains
                TicketKindUi.Cinema -> Res.string.kind_cinema
            }
            PlazaFilterChip(stringResource(text), selected = kind == selected) {
                onIntent(SearchIntent.KindSelected(kind))
            }
        }
    }
}

@Composable
private fun Loading(kind: TicketKindUi) {
    val text = when (kind) {
        TicketKindUi.Trains -> Res.string.search_loading
        TicketKindUi.Cinema -> Res.string.films_loading
    }
    LoadingPlaceholder(stringResource(text), PaddingValues()) { repeat(3) { SkeletonCard(SkeletonRowLines) } }
}

@Composable
private fun Trains(state: SearchUiState, onIntent: (SearchIntent) -> Unit) {
    state.hold?.let { HoldCard(it, onIntent) }
    Cities(state, onIntent)
    SectionHeader(stringResource(Res.string.search_when))
    DayChips(state.days, state.epochDay) { onIntent(SearchIntent.DaySelected(it)) }
    Next(state.next, onIntent)
    MyTicketsButton(Modifier.fillMaxWidth().padding(top = PlazaSpacing.xs), onIntent)
    PlazaCaption(stringResource(Res.string.search_note), Modifier.padding(PlazaSpacing.xxs))
}

@Composable
private fun Films(state: SearchUiState, onIntent: (SearchIntent) -> Unit) {
    state.hold?.let { HoldCard(it, onIntent) }
    Next(state.next, onIntent)
    state.films.chunked(FILMS_IN_ROW).forEach { row ->
        Row(
            modifier = Modifier.padding(top = PlazaSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        ) {
            row.forEach { film ->
                FilmCard(film, Modifier.weight(1f)) { onIntent(SearchIntent.FilmClicked(film.id)) }
            }
            repeat(FILMS_IN_ROW - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    PlazaCaption(stringResource(Res.string.films_note), Modifier.padding(PlazaSpacing.xxs))
}

@Composable
private fun FilmCard(film: FilmUi, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(PlazaRadius.lg))
            .clickable(onClickLabel = stringResource(Res.string.films_open), onClick = onClick)
            .padding(bottom = PlazaSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xxs),
    ) {
        FilmPoster(film.poster, Modifier.fillMaxWidth())
        Text(filmTitle(film), style = PlazaTheme.typography.rowTitle, color = PlazaTheme.colors.textPrimary)
        PlazaCaption(filmFacts(film))
    }
}

@Composable
private fun HoldCard(hold: HoldItem, onIntent: (SearchIntent) -> Unit) {
    PlazaListRow(
        title = stringResource(Res.string.hold_title, countdownText(hold.secondsLeft)),
        subtitle = eventTitle(hold.event),
        onClick = { onIntent(SearchIntent.HoldClicked) },
        onClickLabel = stringResource(Res.string.hold_pay),
    )
}

private enum class Side { From, To }

@Composable
private fun Cities(state: SearchUiState, onIntent: (SearchIntent) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf<Side?>(null) }
    Row(
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlazaRowGroup(Side.entries, Modifier.weight(1f)) { side ->
            val city = if (side == Side.From) state.from else state.to
            PlazaValueRow(
                label = sideText(side),
                value = city?.let { cityName(it) } ?: stringResource(Res.string.search_choose_city),
                onClick = { choosing = side },
            )
        }
        PlazaRoundButton(
            icon = painterResource(Res.drawable.ic_swap),
            contentDescription = stringResource(Res.string.search_swap),
            onClick = { onIntent(SearchIntent.SwapClicked) },
        )
    }
    choosing?.let { side ->
        CitySheet(
            title = sideText(side),
            cities = state.cities,
            selected = if (side == Side.From) state.from else state.to,
            onSelect = { id ->
                onIntent(if (side == Side.From) SearchIntent.FromSelected(id) else SearchIntent.ToSelected(id))
            },
            onClose = { choosing = null },
        )
    }
}

@Composable
private fun sideText(side: Side) =
    stringResource(if (side == Side.From) Res.string.search_from else Res.string.search_to)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CitySheet(
    title: String,
    cities: List<CityUi>,
    selected: CityUi?,
    onSelect: (String) -> Unit,
    onClose: () -> Unit,
) {
    val sheet = rememberPlazaSheetState()
    val hideThen = rememberHideThen(sheet)
    PlazaModalSheet(onDismissRequest = onClose, sheetState = sheet) {
        PlazaSheetHeader(title = title, onCancel = { hideThen(onClose) }, confirmText = null)
        Column(
            Modifier
                .selectableGroup()
                .verticalScroll(rememberScrollState())
                .padding(bottom = PlazaSpacing.lg),
        ) {
            cities.map { it to cityName(it) }.sortedBy { it.second }.forEach { (city, name) ->
                PlazaOptionRow(
                    text = name,
                    selected = city == selected,
                    onClick = {
                        onSelect(city.id)
                        hideThen(onClose)
                    },
                )
            }
        }
    }
}

@Composable
private fun Next(next: TicketOrderItem?, onIntent: (SearchIntent) -> Unit) {
    if (next == null) return
    SectionHeader(stringResource(Res.string.search_next))
    OrderRow(next) { onIntent(SearchIntent.OrderClicked(next.id)) }
}

@Composable
private fun MyTicketsButton(modifier: Modifier, onIntent: (SearchIntent) -> Unit) {
    PlazaButton(
        text = stringResource(Res.string.search_my_tickets),
        onClick = { onIntent(SearchIntent.MyTicketsClicked) },
        modifier = modifier,
        style = PlazaButtonStyle.Secondary,
    )
}

private const val FILMS_IN_ROW = 2

private val previewState = SearchUiState(
    isLoading = false,
    cities = listOf(PreviewTickets.kyiv, PreviewTickets.lviv),
    days = List(5) { DayItem(epochDay = 20_820L + it, daysLeft = it, date = DateUi(2027, 1, 1 + it)) },
    epochDay = 20_820,
)

@Preview
@Composable
private fun SearchDarkPreview() {
    PlazaTheme(darkTheme = true) {
        SearchScreen(
            previewState.copy(
                from = PreviewTickets.kyiv,
                to = PreviewTickets.lviv,
                hold = HoldItem("1", PreviewTickets.dayTrain, secondsLeft = 581),
                next = TicketOrderItem("2", PreviewTickets.nightTrain, tickets = 2, isRefunded = false),
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun SearchLightPreview() {
    PlazaTheme(darkTheme = false) { SearchScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun FilmsDarkPreview() {
    PlazaTheme(darkTheme = true) {
        SearchScreen(
            SearchUiState(
                kind = TicketKindUi.Cinema,
                isLoading = false,
                films = PreviewTickets.films,
                next = TicketOrderItem("2", PreviewTickets.showing, tickets = 2, isRefunded = false),
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun FilmsLightPreview() {
    PlazaTheme(darkTheme = false) {
        SearchScreen(
            SearchUiState(kind = TicketKindUi.Cinema, isLoading = false, films = PreviewTickets.films),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun SearchLoadingPreview() {
    PlazaTheme(darkTheme = true) { SearchScreen(SearchUiState(), onIntent = {}) }
}
