package io.github.patrikstar.plaza.feature.tickets.ui.order

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCaption
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.QrCode
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.fillScrollable
import io.github.patrikstar.plaza.core.designsystem.component.pullToRefresh
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.MessageDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.tickets.presentation.EventUi
import io.github.patrikstar.plaza.feature.tickets.presentation.TicketUi
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import io.github.patrikstar.plaza.feature.tickets.presentation.order.TicketOrderDialog
import io.github.patrikstar.plaza.feature.tickets.presentation.order.TicketOrderIntent
import io.github.patrikstar.plaza.feature.tickets.presentation.order.TicketOrderStatusUi
import io.github.patrikstar.plaza.feature.tickets.presentation.order.TicketOrderUiState
import io.github.patrikstar.plaza.feature.tickets.presentation.order.TicketOrderViewModel
import io.github.patrikstar.plaza.feature.tickets.ui.EventSummary
import io.github.patrikstar.plaza.feature.tickets.ui.PreviewTickets
import io.github.patrikstar.plaza.feature.tickets.ui.eventTitle
import io.github.patrikstar.plaza.feature.tickets.ui.resources.Res
import io.github.patrikstar.plaza.feature.tickets.ui.resources.order_film_past
import io.github.patrikstar.plaza.feature.tickets.ui.resources.order_film_qr
import io.github.patrikstar.plaza.feature.tickets.ui.resources.order_film_qr_hint
import io.github.patrikstar.plaza.feature.tickets.ui.resources.order_loading
import io.github.patrikstar.plaza.feature.tickets.ui.resources.order_past
import io.github.patrikstar.plaza.feature.tickets.ui.resources.order_qr
import io.github.patrikstar.plaza.feature.tickets.ui.resources.order_qr_hint
import io.github.patrikstar.plaza.feature.tickets.ui.resources.order_refund
import io.github.patrikstar.plaza.feature.tickets.ui.resources.order_refunded
import io.github.patrikstar.plaza.feature.tickets.ui.resources.order_title
import io.github.patrikstar.plaza.feature.tickets.ui.resources.refund_body
import io.github.patrikstar.plaza.feature.tickets.ui.resources.refund_confirm
import io.github.patrikstar.plaza.feature.tickets.ui.resources.refund_film_late_body
import io.github.patrikstar.plaza.feature.tickets.ui.resources.refund_late_body
import io.github.patrikstar.plaza.feature.tickets.ui.resources.refund_no_account_body
import io.github.patrikstar.plaza.feature.tickets.ui.resources.refund_no_account_title
import io.github.patrikstar.plaza.feature.tickets.ui.resources.refund_title
import io.github.patrikstar.plaza.feature.tickets.ui.resources.started_title
import io.github.patrikstar.plaza.feature.tickets.ui.seatClassText
import io.github.patrikstar.plaza.feature.tickets.ui.seatPlaceText
import io.github.patrikstar.plaza.feature.tickets.ui.textByKind
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun OrderRoute(
    route: TicketsRoute.Order,
    modifier: Modifier = Modifier,
    viewModel: TicketOrderViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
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
            if (dialog is TicketOrderDialog) RefundDialog(dialog, state.event, viewModel::onIntent, onDismiss)
        },
    )
}

@Composable
private fun RefundDialog(
    dialog: TicketOrderDialog,
    event: EventUi?,
    onIntent: (TicketOrderIntent) -> Unit,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        is TicketOrderDialog.ConfirmRefund -> ConfirmDialog(
            title = stringResource(Res.string.refund_title),
            body = stringResource(Res.string.refund_body, dialog.total),
            confirmText = stringResource(Res.string.refund_confirm),
            onConfirm = {
                onDismiss()
                onIntent(TicketOrderIntent.RefundConfirmed)
            },
            onDismiss = onDismiss,
            isDestructive = true,
        )
        TicketOrderDialog.TooLate -> MessageDialog(
            title = stringResource(Res.string.started_title),
            body = textByKind(event, train = Res.string.refund_late_body, film = Res.string.refund_film_late_body),
            onDismiss = onDismiss,
        )
        is TicketOrderDialog.NoAccount -> MessageDialog(
            title = stringResource(Res.string.refund_no_account_title),
            body = stringResource(Res.string.refund_no_account_body, dialog.currencyCode),
            onDismiss = onDismiss,
        )
    }
}

@Composable
internal fun OrderScreen(
    state: TicketOrderUiState,
    onIntent: (TicketOrderIntent) -> Unit,
    modifier: Modifier = Modifier,
    refresh: PullToRefresh? = null,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.order_title),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(TicketOrderIntent.BackClicked) },
        subtitle = state.event?.let { eventTitle(it) },
        refresh = refresh,
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.order_loading), contentPadding) {
                repeat(3) { SkeletonCard(SkeletonRowLines) }
            }
            return@PlazaScreenScaffold
        }
        Column(
            modifier = Modifier.fillScrollable().padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        ) {
            state.event?.let { event -> PlazaCard(Modifier.fillMaxWidth()) { EventSummary(event) } }
            Text(
                text = when (state.status) {
                    TicketOrderStatusUi.Coming ->
                        textByKind(state.event, train = Res.string.order_qr_hint, film = Res.string.order_film_qr_hint)
                    TicketOrderStatusUi.Past ->
                        textByKind(state.event, train = Res.string.order_past, film = Res.string.order_film_past)
                    TicketOrderStatusUi.Refunded -> stringResource(Res.string.order_refunded, state.total)
                },
                style = PlazaTheme.typography.body,
                color = PlazaTheme.colors.textSecondary,
            )
            state.tickets.forEach { TicketCard(it, showsCode = state.status == TicketOrderStatusUi.Coming) }
            if (state.canRefund) {
                PlazaButton(
                    text = stringResource(Res.string.order_refund),
                    onClick = { onIntent(TicketOrderIntent.RefundClicked) },
                    modifier = Modifier.fillMaxWidth(),
                    style = PlazaButtonStyle.Secondary,
                )
            }
        }
    }
}

@Composable
private fun TicketCard(ticket: TicketUi, showsCode: Boolean) {
    PlazaCard(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = seatPlaceText(ticket.section, ticket.row, ticket.number),
                        style = PlazaTheme.typography.rowTitle,
                        color = PlazaTheme.colors.textPrimary,
                    )
                    PlazaCaption(seatClassText(ticket.seatClass))
                }
                AmountText(ticket.price, AmountDirection.Neutral, accessibilityLabel = ticket.price)
            }
            val code = ticket.qrText
            if (showsCode && code != null) {
                val description = ticket.row?.let { stringResource(Res.string.order_film_qr, it, ticket.number) }
                    ?: stringResource(Res.string.order_qr, ticket.section, ticket.number)
                QrCode(code, description)
            }
        }
    }
}

private val previewState = TicketOrderUiState(
    isLoading = false,
    event = PreviewTickets.dayTrain,
    tickets = PreviewTickets.tickets,
    total = "₴ 1 298,00",
    canRefund = true,
)

@Preview
@Composable
private fun OrderDarkPreview() {
    PlazaTheme(darkTheme = true) { OrderScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun OrderLightPreview() {
    PlazaTheme(darkTheme = false) { OrderScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun OrderFilmPreview() {
    PlazaTheme(darkTheme = true) {
        OrderScreen(
            previewState.copy(event = PreviewTickets.showing, tickets = PreviewTickets.filmTickets, total = "₴ 400,00"),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun OrderRefundedPreview() {
    PlazaTheme(darkTheme = true) {
        OrderScreen(previewState.copy(status = TicketOrderStatusUi.Refunded, canRefund = false), onIntent = {})
    }
}
