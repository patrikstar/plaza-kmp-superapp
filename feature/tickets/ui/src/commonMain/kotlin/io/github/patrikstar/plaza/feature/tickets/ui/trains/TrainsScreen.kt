package io.github.patrikstar.plaza.feature.tickets.ui.trains

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCaption
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.component.fillScrollable
import io.github.patrikstar.plaza.core.designsystem.component.pullToRefresh
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.feature.tickets.presentation.SeatClassUi
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import io.github.patrikstar.plaza.feature.tickets.presentation.trains.ClassItem
import io.github.patrikstar.plaza.feature.tickets.presentation.trains.TrainItem
import io.github.patrikstar.plaza.feature.tickets.presentation.trains.TrainsIntent
import io.github.patrikstar.plaza.feature.tickets.presentation.trains.TrainsUiState
import io.github.patrikstar.plaza.feature.tickets.presentation.trains.TrainsViewModel
import io.github.patrikstar.plaza.feature.tickets.ui.EventSummary
import io.github.patrikstar.plaza.feature.tickets.ui.PreviewTickets
import io.github.patrikstar.plaza.feature.tickets.ui.resources.Res
import io.github.patrikstar.plaza.feature.tickets.ui.resources.ic_tickets
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_free
import io.github.patrikstar.plaza.feature.tickets.ui.resources.trains_choose_seats
import io.github.patrikstar.plaza.feature.tickets.ui.resources.trains_empty_body
import io.github.patrikstar.plaza.feature.tickets.ui.resources.trains_empty_title
import io.github.patrikstar.plaza.feature.tickets.ui.resources.trains_loading
import io.github.patrikstar.plaza.feature.tickets.ui.resources.trains_sold_out
import io.github.patrikstar.plaza.feature.tickets.ui.resources.trains_title
import io.github.patrikstar.plaza.feature.tickets.ui.routeText
import io.github.patrikstar.plaza.feature.tickets.ui.seatClassText
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun TrainsRoute(
    route: TicketsRoute.Trains,
    modifier: Modifier = Modifier,
    viewModel: TrainsViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    TrainsScreen(
        state = state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        refresh = viewModel.pullToRefresh(overlays, isEnabled = !state.isLoading),
    )
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun TrainsScreen(
    state: TrainsUiState,
    onIntent: (TrainsIntent) -> Unit,
    modifier: Modifier = Modifier,
    refresh: PullToRefresh? = null,
) {
    val from = state.from
    val to = state.to
    PlazaScreenScaffold(
        title = if (from != null && to != null) routeText(from, to) else stringResource(Res.string.trains_title),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(TrainsIntent.BackClicked) },
        subtitle = PlazaStrings.shortDate(state.date),
        refresh = refresh,
    ) { contentPadding ->
        when {
            state.isLoading -> LoadingPlaceholder(stringResource(Res.string.trains_loading), contentPadding) {
                repeat(4) { SkeletonCard(SkeletonRowLines) }
            }
            state.isEmpty -> StateMessage(
                title = stringResource(Res.string.trains_empty_title),
                body = stringResource(Res.string.trains_empty_body),
                contentPadding = contentPadding,
                modifier = Modifier.fillScrollable(),
                icon = painterResource(Res.drawable.ic_tickets),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                items(state.trains, key = { it.eventId }) { train ->
                    TrainCard(train) { onIntent(TrainsIntent.TrainClicked(train.eventId)) }
                }
            }
        }
    }
}

@Composable
private fun TrainCard(train: TrainItem, onClick: () -> Unit) {
    val clickable = Modifier
        .clip(RoundedCornerShape(PlazaRadius.lg))
        .clickable(onClickLabel = stringResource(Res.string.trains_choose_seats), onClick = onClick)
    PlazaCard(Modifier.fillMaxWidth().then(if (train.isSoldOut) Modifier else clickable)) {
        Column(verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm)) {
            EventSummary(train.event)
            HorizontalDivider(color = PlazaTheme.colors.borderSubtle)
            if (train.isSoldOut) {
                PlazaCaption(stringResource(Res.string.trains_sold_out))
            } else {
                train.classes.forEach { ClassRow(it) }
            }
        }
    }
}

@Composable
private fun ClassRow(item: ClassItem) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = seatClassText(item.seatClass),
                style = PlazaTheme.typography.body,
                color = PlazaTheme.colors.textPrimary,
            )
            PlazaCaption(
                if (item.free == 0) {
                    stringResource(Res.string.trains_sold_out)
                } else {
                    pluralStringResource(Res.plurals.seats_free, item.free, item.free)
                },
            )
        }
        AmountText(item.price, AmountDirection.Neutral, accessibilityLabel = item.price)
    }
}

private val previewState = TrainsUiState(
    date = DateUi(2027, 1, 3),
    isLoading = false,
    from = PreviewTickets.kyiv,
    to = PreviewTickets.lviv,
    trains = listOf(
        TrainItem(
            eventId = "1",
            event = PreviewTickets.dayTrain,
            classes = listOf(
                ClassItem(SeatClassUi.Second, "₴ 649,00", free = 121),
                ClassItem(SeatClassUi.First, "₴ 1 038,00", free = 0),
            ),
        ),
        TrainItem(
            eventId = "2",
            event = PreviewTickets.nightTrain,
            classes = listOf(ClassItem(SeatClassUi.UpperBerth, "₴ 637,00", free = 0)),
        ),
    ),
)

@Preview
@Composable
private fun TrainsDarkPreview() {
    PlazaTheme(darkTheme = true) { TrainsScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun TrainsLightPreview() {
    PlazaTheme(darkTheme = false) { TrainsScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun TrainsEmptyPreview() {
    PlazaTheme(darkTheme = true) { TrainsScreen(previewState.copy(trains = emptyList()), onIntent = {}) }
}
