package io.github.patrikstar.plaza.feature.tickets.ui.checkout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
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
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCaption
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaLabeledText
import io.github.patrikstar.plaza.core.designsystem.component.PlazaOptionRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaRowGroup
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.fillScrollable
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.MessageDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.tickets.presentation.TicketUi
import io.github.patrikstar.plaza.feature.tickets.presentation.checkout.PayingCardItem
import io.github.patrikstar.plaza.feature.tickets.presentation.checkout.TicketCheckoutDialog
import io.github.patrikstar.plaza.feature.tickets.presentation.checkout.TicketCheckoutIntent
import io.github.patrikstar.plaza.feature.tickets.presentation.checkout.TicketCheckoutUiState
import io.github.patrikstar.plaza.feature.tickets.presentation.checkout.TicketCheckoutViewModel
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import io.github.patrikstar.plaza.feature.tickets.ui.EventSummary
import io.github.patrikstar.plaza.feature.tickets.ui.PreviewTickets
import io.github.patrikstar.plaza.feature.tickets.ui.countdownText
import io.github.patrikstar.plaza.feature.tickets.ui.resources.Res
import io.github.patrikstar.plaza.feature.tickets.ui.resources.card_frozen_body
import io.github.patrikstar.plaza.feature.tickets.ui.resources.card_frozen_title
import io.github.patrikstar.plaza.feature.tickets.ui.resources.card_unusable_body
import io.github.patrikstar.plaza.feature.tickets.ui.resources.card_unusable_title
import io.github.patrikstar.plaza.feature.tickets.ui.resources.checkout_card
import io.github.patrikstar.plaza.feature.tickets.ui.resources.checkout_film_note
import io.github.patrikstar.plaza.feature.tickets.ui.resources.checkout_loading
import io.github.patrikstar.plaza.feature.tickets.ui.resources.checkout_no_cards
import io.github.patrikstar.plaza.feature.tickets.ui.resources.checkout_note
import io.github.patrikstar.plaza.feature.tickets.ui.resources.checkout_pay
import io.github.patrikstar.plaza.feature.tickets.ui.resources.checkout_time_left
import io.github.patrikstar.plaza.feature.tickets.ui.resources.checkout_title
import io.github.patrikstar.plaza.feature.tickets.ui.resources.checkout_total
import io.github.patrikstar.plaza.feature.tickets.ui.resources.leave_body
import io.github.patrikstar.plaza.feature.tickets.ui.resources.leave_confirm
import io.github.patrikstar.plaza.feature.tickets.ui.resources.leave_stay
import io.github.patrikstar.plaza.feature.tickets.ui.resources.leave_title
import io.github.patrikstar.plaza.feature.tickets.ui.resources.no_money_body
import io.github.patrikstar.plaza.feature.tickets.ui.resources.no_money_title
import io.github.patrikstar.plaza.feature.tickets.ui.resources.time_over_body
import io.github.patrikstar.plaza.feature.tickets.ui.resources.time_over_title
import io.github.patrikstar.plaza.feature.tickets.ui.seatClassText
import io.github.patrikstar.plaza.feature.tickets.ui.seatPlaceText
import io.github.patrikstar.plaza.feature.tickets.ui.textByKind
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun CheckoutRoute(
    route: TicketsRoute.Checkout,
    modifier: Modifier = Modifier,
    viewModel: TicketCheckoutViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    CheckoutScreen(state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            if (dialog is TicketCheckoutDialog) TicketCheckoutDialog(dialog, viewModel::onIntent, onDismiss)
        },
    )
}

@Composable
private fun TicketCheckoutDialog(
    dialog: TicketCheckoutDialog,
    onIntent: (TicketCheckoutIntent) -> Unit,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        TicketCheckoutDialog.ConfirmLeave -> ConfirmDialog(
            title = stringResource(Res.string.leave_title),
            body = stringResource(Res.string.leave_body),
            confirmText = stringResource(Res.string.leave_confirm),
            onConfirm = {
                onDismiss()
                onIntent(TicketCheckoutIntent.LeaveConfirmed)
            },
            onDismiss = onDismiss,
            isDestructive = true,
            dismissText = stringResource(Res.string.leave_stay),
        )
        TicketCheckoutDialog.TimeOver -> MessageDialog(
            title = stringResource(Res.string.time_over_title),
            body = stringResource(Res.string.time_over_body),
            onDismiss = {
                onDismiss()
                onIntent(TicketCheckoutIntent.TimeOverConfirmed)
            },
        )
        TicketCheckoutDialog.NotEnoughMoney -> MessageDialog(
            title = stringResource(Res.string.no_money_title),
            body = stringResource(Res.string.no_money_body),
            onDismiss = onDismiss,
        )
        TicketCheckoutDialog.CardFrozen -> MessageDialog(
            title = stringResource(Res.string.card_frozen_title),
            body = stringResource(Res.string.card_frozen_body),
            onDismiss = onDismiss,
        )
        TicketCheckoutDialog.CardUnusable -> MessageDialog(
            title = stringResource(Res.string.card_unusable_title),
            body = stringResource(Res.string.card_unusable_body),
            onDismiss = onDismiss,
        )
    }
}

@Composable
internal fun CheckoutScreen(
    state: TicketCheckoutUiState,
    onIntent: (TicketCheckoutIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.checkout_title),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(TicketCheckoutIntent.BackClicked) },
        actionBar = if (state.isLoading) {
            null
        } else {
            {
                PlazaButton(
                    text = stringResource(Res.string.checkout_pay, state.total),
                    onClick = { onIntent(TicketCheckoutIntent.PayClicked) },
                    modifier = Modifier.weight(1f),
                    enabled = state.cardId != null,
                )
            }
        },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.checkout_loading), contentPadding) {
                repeat(3) { SkeletonCard(SkeletonRowLines) }
            }
        } else {
            Column(
                modifier = Modifier.fillScrollable().padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                Text(
                    text = stringResource(Res.string.checkout_time_left, countdownText(state.secondsLeft)),
                    style = PlazaTheme.typography.title,
                    color = PlazaTheme.colors.textPrimary,
                )
                state.event?.let { event -> PlazaCard(Modifier.fillMaxWidth()) { EventSummary(event) } }
                Seats(state.tickets, state.total)
                SectionHeader(stringResource(Res.string.checkout_card))
                Cards(state, onIntent)
                PlazaCaption(
                    textByKind(state.event, train = Res.string.checkout_note, film = Res.string.checkout_film_note),
                    Modifier.padding(PlazaSpacing.xxs),
                )
            }
        }
    }
    // The system's back asks before it gives the seats up, as the arrow does.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = !state.isLoading,
        onBackCompleted = { onIntent(TicketCheckoutIntent.BackClicked) },
    )
}

@Composable
private fun Seats(tickets: List<TicketUi>, total: String) {
    PlazaCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm)) {
            tickets.forEach { ticket ->
                PriceRow(ticket.price) {
                    PlazaLabeledText(
                        label = seatClassText(ticket.seatClass),
                        value = seatPlaceText(ticket.section, ticket.row, ticket.number),
                    )
                }
            }
            HorizontalDivider(color = PlazaTheme.colors.borderSubtle)
            PriceRow(total) {
                Text(stringResource(Res.string.checkout_total), style = PlazaTheme.typography.rowTitle)
            }
        }
    }
}

@Composable
private fun PriceRow(price: String, label: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        label()
        AmountText(price, AmountDirection.Neutral, accessibilityLabel = price)
    }
}

@Composable
private fun Cards(state: TicketCheckoutUiState, onIntent: (TicketCheckoutIntent) -> Unit) {
    if (state.cards.isEmpty()) {
        Text(
            text = stringResource(Res.string.checkout_no_cards, state.currencyCode),
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.statusWarning,
        )
        return
    }
    PlazaRowGroup(state.cards, Modifier.selectableGroup()) { card ->
        PlazaOptionRow(
            text = listOfNotNull(card.name, card.number).joinToString(" "),
            selected = card.id == state.cardId,
            onClick = { onIntent(TicketCheckoutIntent.CardSelected(card.id)) },
        )
    }
}

private val previewState = TicketCheckoutUiState(
    isLoading = false,
    event = PreviewTickets.dayTrain,
    tickets = PreviewTickets.tickets,
    total = "₴ 1 298,00",
    currencyCode = "UAH",
    secondsLeft = 581,
    cards = listOf(PayingCardItem("1", "•••• 4826", name = null), PayingCardItem("2", "•••• 7708", name = "Online")),
    cardId = "1",
)

@Preview
@Composable
private fun CheckoutDarkPreview() {
    PlazaTheme(darkTheme = true) { CheckoutScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun CheckoutWithoutCardsPreview() {
    PlazaTheme(darkTheme = false) {
        CheckoutScreen(previewState.copy(cards = emptyList(), cardId = null), onIntent = {})
    }
}
