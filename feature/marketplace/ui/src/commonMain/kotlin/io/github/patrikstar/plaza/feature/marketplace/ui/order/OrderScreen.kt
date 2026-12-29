package io.github.patrikstar.plaza.feature.marketplace.ui.order

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.InitialAvatar
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.pullToRefresh
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.MessageDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.marketplace.presentation.MarketplaceDayUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.MomentUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import io.github.patrikstar.plaza.feature.marketplace.presentation.order.OrderDialog
import io.github.patrikstar.plaza.feature.marketplace.presentation.order.OrderEnderUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.order.OrderIntent
import io.github.patrikstar.plaza.feature.marketplace.presentation.order.OrderUiState
import io.github.patrikstar.plaza.feature.marketplace.presentation.order.OrderViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.order.ParcelStepKindUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.order.ParcelStepUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.order.ParcelUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.orders.OrderStatusUi
import io.github.patrikstar.plaza.feature.marketplace.ui.RowPhoto
import io.github.patrikstar.plaza.feature.marketplace.ui.dayText
import io.github.patrikstar.plaza.feature.marketplace.ui.longDayText
import io.github.patrikstar.plaza.feature.marketplace.ui.orders.orderStatusText
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.Res
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_open
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_write_short
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_cancel_body_buyer
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_cancel_body_seller
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_cancel_confirm
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_cancel_purchase
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_cancel_sale
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_cancel_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_cancelled_by_me
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_cancelled_by_person
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_cancelled_deadline
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_cancelled_delivery
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_collect
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_collected_buyer
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_completed_buyer
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_completed_deadline_buyer
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_completed_seller
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_greeting
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_hand_over
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_handed_over_buyer
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_handed_over_seller
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_loading
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_money_back_buyer
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_money_back_seller
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_moved_on_body
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_moved_on_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_paid_buyer
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_paid_parcel_buyer
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_paid_parcel_seller
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_paid_seller
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_person_buyer
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_person_seller
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_purchase
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_ready_buyer
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_ready_seller
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_received
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_received_body
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_received_confirm
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_received_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_sale
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_send
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_shipped_buyer
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.order_shipped_seller
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun OrderRoute(
    route: MarketplaceRoute.Order,
    modifier: Modifier = Modifier,
    viewModel: OrderViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    OrderScreen(
        state = state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        refresh = viewModel.pullToRefresh(overlays, isEnabled = !state.isLoading),
    )
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            if (dialog is OrderDialog) Dialog(dialog, viewModel::onIntent, onDismiss)
        },
    )
}

@Composable
private fun Dialog(dialog: OrderDialog, onIntent: (OrderIntent) -> Unit, onDismiss: () -> Unit) {
    when (dialog) {
        is OrderDialog.ConfirmReceived -> ConfirmDialog(
            title = stringResource(Res.string.order_received_title, dialog.price),
            body = stringResource(Res.string.order_received_body, dialog.personName),
            confirmText = stringResource(Res.string.order_received_confirm),
            onConfirm = { onIntent(OrderIntent.ReceivedConfirmed) },
            onDismiss = onDismiss,
        )
        is OrderDialog.ConfirmCancel -> ConfirmDialog(
            title = stringResource(Res.string.order_cancel_title),
            body = stringResource(
                if (dialog.isMineToSell) Res.string.order_cancel_body_seller else Res.string.order_cancel_body_buyer,
            ),
            confirmText = stringResource(Res.string.order_cancel_confirm),
            onConfirm = { onIntent(OrderIntent.CancelConfirmed) },
            onDismiss = onDismiss,
            isDestructive = true,
        )
        OrderDialog.MovedOn -> MessageDialog(
            title = stringResource(Res.string.order_moved_on_title),
            body = stringResource(Res.string.order_moved_on_body),
            onDismiss = onDismiss,
        )
    }
}

@Composable
internal fun OrderScreen(
    state: OrderUiState,
    onIntent: (OrderIntent) -> Unit,
    modifier: Modifier = Modifier,
    refresh: PullToRefresh? = null,
) {
    PlazaScreenScaffold(
        title = stringResource(if (state.isMineToSell) Res.string.order_sale else Res.string.order_purchase),
        modifier = modifier,
        refresh = refresh,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(OrderIntent.BackClicked) },
        actionBar = if (state.isLoading) null else ({ Actions(state, onIntent) }),
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.order_loading), contentPadding) {
                repeat(3) { SkeletonCard(SkeletonRowLines) }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                PlazaListRow(
                    title = state.title,
                    subtitle = listOfNotNull(state.price, state.createdOn?.let { dayText(it) }).joinToString(" · "),
                    onClick = if (state.coverUrl == null) null else ({ onIntent(OrderIntent.ListingClicked) }),
                    onClickLabel = stringResource(Res.string.listing_open),
                    leading = { RowPhoto(state.coverUrl) },
                )
                Status(state)
                state.parcel?.let { ParcelCard(it) }
                PlazaListRow(
                    title = state.personName,
                    subtitle = stringResource(
                        if (state.isMineToSell) Res.string.order_person_buyer else Res.string.order_person_seller,
                    ),
                    leading = { InitialAvatar(state.personName) },
                )
                if (state.canCancel) Cancel(state, onIntent)
            }
        }
    }
}

@Composable
private fun RowScope.Actions(state: OrderUiState, onIntent: (OrderIntent) -> Unit) {
    val step = when {
        state.canHandOver ->
            (if (state.parcel == null) Res.string.order_hand_over else Res.string.order_send) to
                OrderIntent.HandOverClicked
        state.canCollect -> Res.string.order_collect to OrderIntent.CollectClicked
        state.canConfirmReceived -> Res.string.order_received to OrderIntent.ReceivedClicked
        else -> null
    }
    val greeting = stringResource(Res.string.order_greeting, state.title)
    PlazaButton(
        text = stringResource(Res.string.listing_write_short),
        onClick = { onIntent(OrderIntent.WriteClicked(greeting)) },
        modifier = Modifier.weight(1f),
        style = PlazaButtonStyle.Secondary,
    )
    step?.let { (text, intent) ->
        PlazaButton(stringResource(text), onClick = { onIntent(intent) }, modifier = Modifier.weight(1f))
    }
}

/** Where the money is and what comes next, in words; read out when the other person does their step. */
@Composable
private fun Status(state: OrderUiState) {
    PlazaCard(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(
            text = orderStatusText(state.status),
            style = PlazaTheme.typography.title,
            color = if (state.status == OrderStatusUi.Completed) {
                PlazaTheme.colors.amountPositive
            } else {
                PlazaTheme.colors.textPrimary
            },
        )
        Text(
            text = explanation(state),
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textSecondary,
            modifier = Modifier.padding(top = PlazaSpacing.xxs),
        )
    }
}

@Composable
private fun explanation(state: OrderUiState): String {
    val isSeller = state.isMineToSell
    val deadline = state.deadline?.let { longDayText(it) }.orEmpty()
    return when (state.status) {
        OrderStatusUi.Paid -> stringResource(
            when {
                state.parcel != null && isSeller -> Res.string.order_paid_parcel_seller
                state.parcel != null -> Res.string.order_paid_parcel_buyer
                isSeller -> Res.string.order_paid_seller
                else -> Res.string.order_paid_buyer
            },
            state.personName,
            deadline,
        )
        OrderStatusUi.Shipped -> if (isSeller) {
            stringResource(Res.string.order_shipped_seller, state.personName)
        } else {
            stringResource(Res.string.order_shipped_buyer)
        }
        OrderStatusUi.Ready -> readyText(state)
        OrderStatusUi.HandedOver -> stringResource(
            when {
                isSeller -> Res.string.order_handed_over_seller
                state.parcel != null -> Res.string.order_collected_buyer
                else -> Res.string.order_handed_over_buyer
            },
            state.personName,
            deadline,
        )
        OrderStatusUi.Completed -> when {
            isSeller -> stringResource(Res.string.order_completed_seller)
            state.endedBy == OrderEnderUi.Deadline ->
                stringResource(Res.string.order_completed_deadline_buyer, state.personName)
            else -> stringResource(Res.string.order_completed_buyer, state.personName)
        }
        OrderStatusUi.Cancelled -> "${cancelledText(state)} ${stringResource(
            if (isSeller) Res.string.order_money_back_seller else Res.string.order_money_back_buyer,
        )}"
    }
}

@Composable
private fun readyText(state: OrderUiState): String {
    val collectBy = state.parcel?.collectBy?.let { longDayText(it) }.orEmpty()
    return if (state.isMineToSell) {
        stringResource(Res.string.order_ready_seller, state.personName, collectBy)
    } else {
        stringResource(Res.string.order_ready_buyer, state.parcel?.lockerId.orEmpty(), collectBy)
    }
}

@Composable
private fun cancelledText(state: OrderUiState): String = when (state.endedBy) {
    OrderEnderUi.Deadline, null -> stringResource(Res.string.order_cancelled_deadline)
    OrderEnderUi.Delivery -> stringResource(Res.string.order_cancelled_delivery)
    if (state.isMineToSell) OrderEnderUi.Seller else OrderEnderUi.Buyer ->
        stringResource(Res.string.order_cancelled_by_me)
    else -> stringResource(Res.string.order_cancelled_by_person, state.personName)
}

@Composable
private fun Cancel(state: OrderUiState, onIntent: (OrderIntent) -> Unit) {
    TextButton(onClick = { onIntent(OrderIntent.CancelClicked) }, modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(
                if (state.isMineToSell) Res.string.order_cancel_sale else Res.string.order_cancel_purchase,
            ),
            style = PlazaTheme.typography.label,
            color = PlazaTheme.colors.amountNegative,
        )
    }
}

private val previewState = OrderUiState(
    isLoading = false,
    title = "City bike with a basket",
    price = "₴ 6 500,00",
    coverUrl = "1",
    personName = "Marko",
    status = OrderStatusUi.HandedOver,
    createdOn = MarketplaceDayUi(2026, 12, 18, isToday = false, isYesterday = false),
    deadline = MarketplaceDayUi(2027, 1, 3, isToday = false, isYesterday = false),
    canConfirmReceived = true,
)

@Preview
@Composable
private fun PurchaseHandedOverPreview() {
    PlazaTheme(darkTheme = false) { OrderScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun SalePaidPreview() {
    PlazaTheme(darkTheme = true) {
        OrderScreen(
            previewState.copy(
                isMineToSell = true,
                status = OrderStatusUi.Paid,
                canConfirmReceived = false,
                canHandOver = true,
                canCancel = true,
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun ParcelReadyPreview() {
    val today = MarketplaceDayUi(2026, 12, 26, isToday = true, isYesterday = false)
    PlazaTheme(darkTheme = false) {
        OrderScreen(
            previewState.copy(
                status = OrderStatusUi.Ready,
                canConfirmReceived = false,
                canCollect = true,
                parcel = ParcelUi(
                    number = "4821 0573 9164",
                    lockerId = "LVI03",
                    city = "Lviv",
                    address = "Naukova Street 35",
                    steps = listOf(
                        ParcelStepUi(ParcelStepKindUi.Accepted, MomentUi(today, "10:15")),
                        ParcelStepUi(ParcelStepKindUi.InTransit, MomentUi(today, "11:40")),
                        ParcelStepUi(ParcelStepKindUi.Ready, MomentUi(today, "14:05")),
                        ParcelStepUi(ParcelStepKindUi.Collected, at = null),
                    ),
                    collectBy = MarketplaceDayUi(2026, 12, 29, isToday = false, isYesterday = false),
                ),
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun PurchaseCancelledPreview() {
    PlazaTheme(darkTheme = false) {
        OrderScreen(
            previewState.copy(
                status = OrderStatusUi.Cancelled,
                endedBy = OrderEnderUi.Seller,
                deadline = null,
                canConfirmReceived = false,
            ),
            onIntent = {},
        )
    }
}
