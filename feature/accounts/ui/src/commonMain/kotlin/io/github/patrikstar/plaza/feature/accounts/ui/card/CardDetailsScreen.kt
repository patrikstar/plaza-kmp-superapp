package io.github.patrikstar.plaza.feature.accounts.ui.card

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.effect.ObserveEffects
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.accounts.presentation.card.CardDetailsDialog
import io.github.patrikstar.plaza.feature.accounts.presentation.card.CardDetailsEffect
import io.github.patrikstar.plaza.feature.accounts.presentation.card.CardDetailsIntent
import io.github.patrikstar.plaza.feature.accounts.presentation.card.CardDetailsUiState
import io.github.patrikstar.plaza.feature.accounts.presentation.card.CardDetailsViewModel
import io.github.patrikstar.plaza.feature.accounts.ui.resources.Res
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_details_hint
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_flip_hint
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_freeze
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_freeze_body
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_frozen_done
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_hide_details
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_history
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_loading
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_show_details
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_title
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_unfrozen_done
import io.github.patrikstar.plaza.feature.accounts.ui.resources.close_card
import io.github.patrikstar.plaza.feature.accounts.ui.resources.close_card_body
import io.github.patrikstar.plaza.feature.accounts.ui.resources.close_card_confirm
import io.github.patrikstar.plaza.feature.accounts.ui.resources.close_card_title
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
public fun CardDetailsRoute(
    cardId: String,
    modifier: Modifier = Modifier,
    viewModel: CardDetailsViewModel = koinViewModel(key = cardId) { parametersOf(cardId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is CardDetailsEffect.FreezeChanged -> snackbarHostState.showSnackbar(
                getString(if (effect.isFrozen) Res.string.card_frozen_done else Res.string.card_unfrozen_done),
            )
        }
    }
    CardDetailsScreen(
        state = state,
        onIntent = viewModel::onIntent,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
    ScreenOverlays(
        overlays = overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            if (dialog is CardDetailsDialog.ConfirmClose) {
                ConfirmDialog(
                    title = stringResource(Res.string.close_card_title, dialog.cardLast4),
                    body = stringResource(Res.string.close_card_body),
                    confirmText = stringResource(Res.string.close_card_confirm),
                    onConfirm = { viewModel.onIntent(CardDetailsIntent.CloseConfirmed) },
                    onDismiss = onDismiss,
                    isDestructive = true,
                )
            }
        },
    )
}

@Composable
internal fun CardDetailsScreen(
    state: CardDetailsUiState,
    onIntent: (CardDetailsIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState? = null,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.card_title),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(CardDetailsIntent.BackClicked) },
        snackbarHostState = snackbarHostState,
    ) { contentPadding ->
        val face = state.face
        if (state.isLoading || face == null) {
            LoadingPlaceholder(stringResource(Res.string.card_loading), contentPadding) {
                SkeletonCard(SkeletonRowLines, Modifier.height(200.dp))
                repeat(2) { SkeletonCard(SkeletonRowLines) }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
            ) {
                var isFlipped by rememberSaveable { mutableStateOf(false) }
                BankCardView(
                    face = face,
                    isFlipped = isFlipped,
                    onClick = { isFlipped = !isFlipped },
                    onClickLabel = stringResource(Res.string.card_flip_hint),
                )
                Text(
                    text = stringResource(
                        if (state.isRevealed) Res.string.card_details_hint else Res.string.card_flip_hint,
                    ),
                    style = PlazaTheme.typography.caption,
                    color = PlazaTheme.colors.textSecondary,
                )
                PlazaButton(
                    text = stringResource(
                        if (state.isRevealed) Res.string.card_hide_details else Res.string.card_show_details,
                    ),
                    onClick = { onIntent(CardDetailsIntent.RevealToggled) },
                    style = PlazaButtonStyle.Secondary,
                    modifier = Modifier.fillMaxWidth(),
                )
                FreezeRow(isFrozen = face.isFrozen, onToggle = { onIntent(CardDetailsIntent.FreezeToggled) })
                PlazaListRow(
                    title = state.accountName,
                    subtitle = state.currencyCode,
                    onClick = { onIntent(CardDetailsIntent.HistoryClicked) },
                    onClickLabel = stringResource(Res.string.card_history),
                    contentDescription = "${state.accountName}, ${state.balance}",
                ) {
                    AmountText(
                        formattedAmount = state.balance,
                        direction = AmountDirection.Neutral,
                        accessibilityLabel = state.balance,
                    )
                }
                TextButton(
                    onClick = { onIntent(CardDetailsIntent.CloseClicked) },
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text(stringResource(Res.string.close_card), color = PlazaTheme.colors.textSecondary)
                }
            }
        }
    }
}

/** The whole card toggles, like a settings row; the switch only shows the state. */
@Composable
private fun FreezeRow(isFrozen: Boolean, onToggle: () -> Unit) {
    PlazaCard(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isFrozen, role = Role.Switch, onValueChange = { onToggle() }),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.card_freeze), style = PlazaTheme.typography.title)
                Text(
                    stringResource(Res.string.card_freeze_body),
                    style = PlazaTheme.typography.caption,
                    color = PlazaTheme.colors.textSecondary,
                )
            }
            Spacer(Modifier.width(PlazaSpacing.sm))
            Switch(checked = isFrozen, onCheckedChange = null)
        }
    }
}

private val previewState = CardDetailsUiState(
    isLoading = false,
    face = previewFace,
    accountName = "Regular account",
    currencyCode = "UAH",
    balance = "₴ 48 210,50",
)

@Preview
@Composable
private fun CardDetailsDarkPreview() {
    PlazaTheme(darkTheme = true) { CardDetailsScreen(state = previewState, onIntent = {}) }
}

@Preview
@Composable
private fun CardDetailsRevealedLightPreview() {
    PlazaTheme(darkTheme = false) {
        CardDetailsScreen(
            state = previewState.copy(
                isRevealed = true,
                face = previewFace.copy(number = "4149 5012 3456 4821", cvv = "417"),
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun CardDetailsFrozenPreview() {
    PlazaTheme(darkTheme = true) {
        CardDetailsScreen(state = previewState.copy(face = previewFace.copy(isFrozen = true)), onIntent = {})
    }
}
