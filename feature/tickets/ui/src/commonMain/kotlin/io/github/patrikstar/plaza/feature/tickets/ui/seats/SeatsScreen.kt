package io.github.patrikstar.plaza.feature.tickets.ui.seats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCaption
import io.github.patrikstar.plaza.core.designsystem.component.PlazaChipRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.core.designsystem.component.PlazaLabeledText
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.sectionHeader
import io.github.patrikstar.plaza.core.designsystem.effect.ObserveEffects
import io.github.patrikstar.plaza.core.designsystem.overlay.MessageDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.tickets.presentation.SeatClassUi
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.AreaUi
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.ChosenSeat
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.ClassPriceUi
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.SeatStatusUi
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.SeatUi
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.SeatsDialog
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.SeatsEffect
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.SeatsIntent
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.SeatsUiState
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.SeatsViewModel
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.SectionItem
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.SectionPlanUi
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.ShapeKindUi
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.ShapeUi
import io.github.patrikstar.plaza.feature.tickets.ui.PreviewTickets
import io.github.patrikstar.plaza.feature.tickets.ui.eventTitle
import io.github.patrikstar.plaza.feature.tickets.ui.resources.Res
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seat_in_row
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seat_number
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seat_place
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seat_row
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_car_free
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_choose
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_chosen
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_continue
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_gone
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_hall_description
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_hall_none_free
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_list
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_loading
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_max
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_none_free
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_plan
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_plan_description
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_taken
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_title
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_yours
import io.github.patrikstar.plaza.feature.tickets.ui.resources.started_body
import io.github.patrikstar.plaza.feature.tickets.ui.resources.started_film_body
import io.github.patrikstar.plaza.feature.tickets.ui.resources.started_title
import io.github.patrikstar.plaza.feature.tickets.ui.seatClassText
import io.github.patrikstar.plaza.feature.tickets.ui.seatPlaceText
import io.github.patrikstar.plaza.feature.tickets.ui.textByKind
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun SeatsRoute(
    route: TicketsRoute.Seats,
    modifier: Modifier = Modifier,
    viewModel: SeatsViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    ObserveEffects(viewModel.effects) { effect ->
        val message = when (effect) {
            is SeatsEffect.SeatsGone -> {
                val seats = effect.seats.map { seat ->
                    seat.row?.let { getString(Res.string.seat_in_row, it, seat.number) }
                        ?: getString(Res.string.seat_place, seat.section, seat.number)
                }
                getString(Res.string.seats_gone, seats.joinToString("; "))
            }
            is SeatsEffect.TooManySeats -> getString(Res.string.seats_max, effect.max)
        }
        snackbarHostState.showSnackbar(message)
    }
    SeatsScreen(state, onIntent = viewModel::onIntent, modifier = modifier, snackbarHostState = snackbarHostState)
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            if (dialog is SeatsDialog.EventStarted) {
                MessageDialog(
                    title = stringResource(Res.string.started_title),
                    body = textByKind(
                        state.event,
                        train = Res.string.started_body,
                        film = Res.string.started_film_body,
                    ),
                    onDismiss = onDismiss,
                )
            }
        },
    )
}

@Composable
internal fun SeatsScreen(
    state: SeatsUiState,
    onIntent: (SeatsIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState? = null,
) {
    val section = state.section
    PlazaScreenScaffold(
        title = stringResource(Res.string.seats_title),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(SeatsIntent.BackClicked) },
        subtitle = state.event?.let { eventTitle(it) },
        snackbarHostState = snackbarHostState,
        actionBar = if (section == null) {
            null
        } else {
            {
                // Here, and not over the plan: the plan would move under the finger with the first seat.
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
                    if (state.chosen.isNotEmpty()) ChosenSeats(state.chosen)
                    PlazaButton(
                        text = state.total?.let { stringResource(Res.string.seats_continue, it) }
                            ?: stringResource(Res.string.seats_choose),
                        onClick = { onIntent(SeatsIntent.ContinueClicked) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = state.chosen.isNotEmpty(),
                    )
                }
            }
        },
    ) { contentPadding ->
        if (section == null) {
            LoadingPlaceholder(stringResource(Res.string.seats_loading), contentPadding) {
                repeat(5) { SkeletonCard(SkeletonRowLines) }
            }
            return@PlazaScreenScaffold
        }
        val isFilm = state.event?.film != null
        val freeSeats = section.seats.filter { it.status != SeatStatusUi.Taken }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        ) {
            item(key = "choices") { Choices(state, section, onIntent) }
            when {
                !state.isList -> item(key = "plan") {
                    SeatPlanCanvas(
                        plan = section,
                        // A carriage is longer than a phone is wide, so it stands. In a hall the screen is always in front.
                        isTurned = state.event?.train != null && section.width > section.height,
                        contentDescription = pluralStringResource(
                            if (isFilm) Res.plurals.seats_hall_description else Res.plurals.seats_plan_description,
                            freeSeats.size,
                            section.name,
                            freeSeats.size,
                        ),
                        onSeatClick = { onIntent(SeatsIntent.SeatClicked(it)) },
                    )
                }
                freeSeats.isEmpty() -> item(key = "full") {
                    val text = if (isFilm) Res.string.seats_hall_none_free else Res.string.seats_none_free
                    PlazaCaption(stringResource(text))
                }
                else -> freeSeats.groupBy { it.row }.forEach { (row, seats) ->
                    if (row != null) sectionHeader(key = "row $row") { stringResource(Res.string.seat_row, row) }
                    items(seats, key = { it.id }) { seat ->
                        SeatRow(seat) { onIntent(SeatsIntent.SeatClicked(seat.id)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Choices(state: SeatsUiState, section: SectionPlanUi, onIntent: (SeatsIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm)) {
        if (state.sections.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
                items(state.sections, key = { it.id }) { item ->
                    PlazaFilterChip(
                        text = stringResource(Res.string.seats_car_free, item.name, item.free),
                        selected = item.id == section.id,
                        onClick = { onIntent(SeatsIntent.SectionSelected(item.id)) },
                    )
                }
            }
        }
        PlazaChipRow {
            PlazaFilterChip(stringResource(Res.string.seats_plan), selected = !state.isList) {
                onIntent(SeatsIntent.ListToggled(isList = false))
            }
            PlazaFilterChip(stringResource(Res.string.seats_list), selected = state.isList) {
                onIntent(SeatsIntent.ListToggled(isList = true))
            }
        }
        if (!state.isList) Legend(section.classes)
    }
}

@Composable
private fun ChosenSeats(chosen: List<ChosenSeat>) {
    val seats = chosen.map { seatPlaceText(it.section, it.row, it.number) }
    Text(
        text = stringResource(Res.string.seats_yours, seats.joinToString("; ")),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = PlazaTheme.typography.body,
        color = PlazaTheme.colors.textPrimary,
    )
}

@Composable
private fun Legend(classes: List<ClassPriceUi>) {
    Column(verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
        classes.forEach { item ->
            LegendItem(SeatStatusUi.Free, item.seatClass, "${seatClassText(item.seatClass)} · ${item.price}")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.md)) {
            LegendItem(SeatStatusUi.Taken, SeatClassUi.Other, stringResource(Res.string.seats_taken))
            LegendItem(SeatStatusUi.Chosen, SeatClassUi.Other, stringResource(Res.string.seats_chosen))
        }
    }
}

@Composable
private fun LegendItem(status: SeatStatusUi, seatClass: SeatClassUi, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SeatSample(status, seatClass)
        PlazaCaption(text)
    }
}

@Composable
private fun SeatRow(seat: SeatUi, onClick: () -> Unit) {
    val isChosen = seat.status == SeatStatusUi.Chosen
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PlazaRadius.lg))
            .background(PlazaTheme.colors.surfaceDefault)
            .toggleable(value = isChosen, role = Role.Checkbox, onValueChange = { onClick() })
            .padding(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The row handles the click and announces the state; the box only draws it.
        Checkbox(
            checked = isChosen,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(checkedColor = PlazaTheme.colors.brandPrimary),
        )
        PlazaLabeledText(
            label = seatClassText(seat.seatClass),
            value = seat.row?.let { stringResource(Res.string.seat_in_row, it, seat.number) }
                ?: stringResource(Res.string.seat_number, seat.number),
            modifier = Modifier.weight(1f),
        )
        AmountText(seat.price, AmountDirection.Neutral, accessibilityLabel = seat.price)
    }
}

/** A short carriage with places like the server's. */
private fun previewSection(seatClasses: List<SeatClassUi>): SectionPlanUi {
    val across = seatClasses.size
    return SectionPlanUi(
        id = "2",
        name = "2",
        width = 128,
        height = across * 12 + 16,
        seats = List(10 * across) { index ->
            val place = index % across
            SeatUi(
                id = "2-${index + 1}",
                number = "${index + 1}",
                seatClass = seatClasses[place],
                price = "₴ 649,00",
                status = when {
                    index in 5..6 -> SeatStatusUi.Chosen
                    index % 3 == 0 -> SeatStatusUi.Taken
                    else -> SeatStatusUi.Free
                },
                area = AreaUi(
                    x = 4 + index / across * 12,
                    y = 4 + place * 12 + if (place >= 2) 10 else 0,
                    width = 10,
                    height = 10,
                ),
            )
        },
        shapes = listOf(ShapeUi(ShapeKindUi.Wall, AreaUi(0, 0, 2, across * 12 + 16))),
        classes = seatClasses.distinct().map { ClassPriceUi(it, "₴ 649,00") },
    )
}

/** As big as the server's first hall. */
private fun previewHall(): SectionPlanUi {
    val seats = List(12 * 16) { index ->
        val row = index / 16
        val place = index % 16
        SeatUi(
            id = "1-${row + 1}-${place + 1}",
            number = "${place + 1}",
            seatClass = if (row >= 10) SeatClassUi.Comfort else SeatClassUi.Standard,
            price = "₴ 200,00",
            status = when {
                row == 5 && place in 7..8 -> SeatStatusUi.Chosen
                index * index % 7 == 2 -> SeatStatusUi.Taken
                else -> SeatStatusUi.Free
            },
            area = AreaUi(
                x = 12 + place * 12 + (if (place >= 4) 10 else 0) + if (place >= 12) 10 else 0,
                y = 20 + row * 14,
                width = 10,
                height = 10,
            ),
            row = "${row + 1}",
        )
    }
    return SectionPlanUi(
        id = "1",
        name = "1",
        width = 234,
        height = 188,
        seats = seats,
        shapes = listOf(ShapeUi(ShapeKindUi.Screen, AreaUi(29, 4, 176, 4))),
        classes = listOf(
            ClassPriceUi(SeatClassUi.Standard, "₴ 200,00"),
            ClassPriceUi(SeatClassUi.Comfort, "₴ 300,00"),
        ),
    )
}

private val previewHallState = SeatsUiState(
    isLoading = false,
    event = PreviewTickets.showing,
    sections = listOf(SectionItem("1", "1", free = 130)),
    section = previewHall(),
    chosen = listOf(ChosenSeat("1-6-8", "1", "8", "6"), ChosenSeat("1-6-9", "1", "9", "6")),
    total = "₴ 400,00",
)

private val previewState = SeatsUiState(
    isLoading = false,
    event = PreviewTickets.dayTrain,
    sections = List(5) { SectionItem("${it + 1}", "${it + 1}", free = it * 7) },
    section = previewSection(List(4) { SeatClassUi.Second }),
    chosen = listOf(ChosenSeat("2-6", "2", "6"), ChosenSeat("2-7", "2", "7")),
    total = "₴ 1 298,00",
)

@Preview
@Composable
private fun SeatsDarkPreview() {
    PlazaTheme(darkTheme = true) { SeatsScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun SeatsLightPreview() {
    PlazaTheme(darkTheme = false) { SeatsScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun SeatsClassesPreview() {
    val classes = listOf(SeatClassUi.UpperBerth, SeatClassUi.LowerBerth, SeatClassUi.First)
    PlazaTheme(darkTheme = true) {
        SeatsScreen(
            previewState.copy(section = previewSection(classes), chosen = emptyList(), total = null),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun SeatsHallDarkPreview() {
    PlazaTheme(darkTheme = true) { SeatsScreen(previewHallState, onIntent = {}) }
}

@Preview
@Composable
private fun SeatsHallLightPreview() {
    PlazaTheme(darkTheme = false) { SeatsScreen(previewHallState, onIntent = {}) }
}

@Preview
@Composable
private fun SeatsHallListPreview() {
    PlazaTheme(darkTheme = true) { SeatsScreen(previewHallState.copy(isList = true), onIntent = {}) }
}

@Preview
@Composable
private fun SeatsListPreview() {
    PlazaTheme(darkTheme = true) { SeatsScreen(previewState.copy(isList = true), onIntent = {}) }
}

@Preview
@Composable
private fun SeatsLoadingPreview() {
    PlazaTheme(darkTheme = true) { SeatsScreen(SeatsUiState(), onIntent = {}) }
}
