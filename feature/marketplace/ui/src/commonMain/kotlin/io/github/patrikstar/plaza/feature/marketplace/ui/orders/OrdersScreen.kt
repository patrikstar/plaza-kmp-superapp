package io.github.patrikstar.plaza.feature.marketplace.ui.orders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.component.fillScrollable
import io.github.patrikstar.plaza.core.designsystem.component.pullToRefresh
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.marketplace.presentation.orders.OrderItem
import io.github.patrikstar.plaza.feature.marketplace.presentation.orders.OrderStatusUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.orders.OrdersIntent
import io.github.patrikstar.plaza.feature.marketplace.presentation.orders.OrdersUiState
import io.github.patrikstar.plaza.feature.marketplace.presentation.orders.OrdersViewModel
import io.github.patrikstar.plaza.feature.marketplace.ui.RowPhoto
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.Res
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.ic_orders
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_status_cancelled
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_status_collect
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_status_completed
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_status_confirm
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_status_hand_over
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_status_handed_over
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_status_paid
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_status_send
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_status_shipped
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.orders_empty_body
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.orders_empty_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.orders_from
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.orders_loading
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.orders_open
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.orders_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.orders_to
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.parcel_ready
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun OrdersRoute(modifier: Modifier = Modifier, viewModel: OrdersViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    OrdersScreen(
        state = state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        refresh = viewModel.pullToRefresh(overlays, isEnabled = !state.isLoading),
    )
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun OrdersScreen(
    state: OrdersUiState,
    onIntent: (OrdersIntent) -> Unit,
    modifier: Modifier = Modifier,
    refresh: PullToRefresh? = null,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.orders_title),
        modifier = modifier,
        refresh = refresh,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(OrdersIntent.BackClicked) },
    ) { contentPadding ->
        when {
            state.isLoading -> LoadingPlaceholder(stringResource(Res.string.orders_loading), contentPadding) {
                repeat(4) { SkeletonCard(SkeletonRowLines) }
            }
            state.orders.isEmpty() -> StateMessage(
                title = stringResource(Res.string.orders_empty_title),
                body = stringResource(Res.string.orders_empty_body),
                contentPadding = contentPadding,
                modifier = Modifier.fillScrollable(),
                icon = painterResource(Res.drawable.ic_orders),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                items(state.orders, key = { it.id }) { order ->
                    OrderRow(order, onClick = { onIntent(OrdersIntent.OrderClicked(order.id)) })
                }
            }
        }
    }
}

@Composable
private fun OrderRow(order: OrderItem, onClick: () -> Unit) {
    val person = if (order.isMineToSell) Res.string.orders_to else Res.string.orders_from
    PlazaListRow(
        title = order.title,
        subtitle = "${stringResource(person, order.personName)} · ${order.price}",
        onClick = onClick,
        onClickLabel = stringResource(Res.string.orders_open),
        leading = { RowPhoto(order.coverUrl) },
        trailing = {
            Text(
                text = if (order.needsMe) nextStepText(order) else orderStatusText(order.status),
                style = PlazaTheme.typography.caption,
                color = if (order.needsMe) PlazaTheme.colors.brandPrimary else PlazaTheme.colors.textSecondary,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(max = 96.dp),
            )
        },
    )
}

@Composable
internal fun orderStatusText(status: OrderStatusUi): String = stringResource(
    when (status) {
        OrderStatusUi.Paid -> Res.string.order_status_paid
        OrderStatusUi.Shipped -> Res.string.order_status_shipped
        OrderStatusUi.Ready -> Res.string.parcel_ready
        OrderStatusUi.HandedOver -> Res.string.order_status_handed_over
        OrderStatusUi.Completed -> Res.string.order_status_completed
        OrderStatusUi.Cancelled -> Res.string.order_status_cancelled
    },
)

@Composable
private fun nextStepText(order: OrderItem): String = stringResource(
    when (order.status) {
        OrderStatusUi.Paid -> if (order.isByParcel) Res.string.order_status_send else Res.string.order_status_hand_over
        OrderStatusUi.Ready -> Res.string.order_status_collect
        else -> Res.string.order_status_confirm
    },
)

@Preview
@Composable
private fun OrdersPreview() {
    val orders = listOf(
        OrderItem("1", "Desk lamp", "₴ 450,00", null, "Marko", isMineToSell = false, OrderStatusUi.HandedOver, true),
        OrderItem("2", "Film camera", "€ 120,00", null, "Sofia", isMineToSell = true, OrderStatusUi.Paid, true),
        OrderItem("3", "Ten books", "₴ 300,00", null, "Marko", isMineToSell = false, OrderStatusUi.Paid, false),
        OrderItem("4", "Headphones", "₴ 900,00", null, "Sofia", isMineToSell = false, OrderStatusUi.Cancelled, false),
    )
    PlazaTheme(darkTheme = false) { OrdersScreen(OrdersUiState(isLoading = false, orders = orders), onIntent = {}) }
}
