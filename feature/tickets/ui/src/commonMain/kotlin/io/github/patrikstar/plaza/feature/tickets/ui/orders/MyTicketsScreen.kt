package io.github.patrikstar.plaza.feature.tickets.ui.orders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.component.fillScrollable
import io.github.patrikstar.plaza.core.designsystem.component.pullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.sectionHeader
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.tickets.presentation.orders.MyTicketsIntent
import io.github.patrikstar.plaza.feature.tickets.presentation.orders.MyTicketsUiState
import io.github.patrikstar.plaza.feature.tickets.presentation.orders.MyTicketsViewModel
import io.github.patrikstar.plaza.feature.tickets.presentation.orders.TicketOrderItem
import io.github.patrikstar.plaza.feature.tickets.ui.OrderRow
import io.github.patrikstar.plaza.feature.tickets.ui.PreviewTickets
import io.github.patrikstar.plaza.feature.tickets.ui.resources.Res
import io.github.patrikstar.plaza.feature.tickets.ui.resources.ic_tickets
import io.github.patrikstar.plaza.feature.tickets.ui.resources.orders_coming
import io.github.patrikstar.plaza.feature.tickets.ui.resources.orders_empty_body
import io.github.patrikstar.plaza.feature.tickets.ui.resources.orders_empty_title
import io.github.patrikstar.plaza.feature.tickets.ui.resources.orders_loading
import io.github.patrikstar.plaza.feature.tickets.ui.resources.orders_past
import io.github.patrikstar.plaza.feature.tickets.ui.resources.orders_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun MyTicketsRoute(
    modifier: Modifier = Modifier,
    viewModel: MyTicketsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    MyTicketsScreen(
        state = state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        refresh = viewModel.pullToRefresh(overlays, isEnabled = !state.isLoading),
    )
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun MyTicketsScreen(
    state: MyTicketsUiState,
    onIntent: (MyTicketsIntent) -> Unit,
    modifier: Modifier = Modifier,
    refresh: PullToRefresh? = null,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.orders_title),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(MyTicketsIntent.BackClicked) },
        refresh = refresh,
    ) { contentPadding ->
        when {
            state.isLoading -> LoadingPlaceholder(stringResource(Res.string.orders_loading), contentPadding) {
                repeat(4) { SkeletonCard(SkeletonRowLines) }
            }
            state.isEmpty -> StateMessage(
                title = stringResource(Res.string.orders_empty_title),
                body = stringResource(Res.string.orders_empty_body),
                contentPadding = contentPadding,
                modifier = Modifier.fillScrollable(),
                icon = painterResource(Res.drawable.ic_tickets),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                if (state.coming.isNotEmpty()) {
                    sectionHeader(key = "coming") { stringResource(Res.string.orders_coming) }
                    rows(state.coming, onIntent)
                }
                if (state.past.isNotEmpty()) {
                    sectionHeader(key = "past") { stringResource(Res.string.orders_past) }
                    rows(state.past, onIntent)
                }
            }
        }
    }
}

private fun LazyListScope.rows(orders: List<TicketOrderItem>, onIntent: (MyTicketsIntent) -> Unit) {
    items(orders, key = { it.id }) { order ->
        OrderRow(order) { onIntent(MyTicketsIntent.OrderClicked(order.id)) }
    }
}

@Preview
@Composable
private fun MyTicketsPreview() {
    PlazaTheme(darkTheme = true) {
        MyTicketsScreen(
            state = MyTicketsUiState(
                isLoading = false,
                coming = listOf(TicketOrderItem("1", PreviewTickets.nightTrain, tickets = 2, isRefunded = false)),
                past = listOf(TicketOrderItem("2", PreviewTickets.dayTrain, tickets = 1, isRefunded = true)),
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun MyTicketsEmptyPreview() {
    PlazaTheme(darkTheme = false) { MyTicketsScreen(MyTicketsUiState(isLoading = false), onIntent = {}) }
}
