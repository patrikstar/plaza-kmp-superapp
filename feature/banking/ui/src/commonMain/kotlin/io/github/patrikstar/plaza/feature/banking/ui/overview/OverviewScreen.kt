package io.github.patrikstar.plaza.feature.banking.ui.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.MiniAppAppearance
import io.github.patrikstar.plaza.core.designsystem.component.MiniAppShortcut
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SettingsButton
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.ContentErrorMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.ContentError
import io.github.patrikstar.plaza.feature.banking.presentation.overview.AccountRow
import io.github.patrikstar.plaza.feature.banking.presentation.overview.MiniAppItem
import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewCard
import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewIntent
import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewUiState
import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewViewModel
import io.github.patrikstar.plaza.feature.banking.ui.card.BankCardView
import io.github.patrikstar.plaza.feature.banking.ui.card.previewFace
import io.github.patrikstar.plaza.feature.banking.ui.resources.Res
import io.github.patrikstar.plaza.feature.banking.ui.resources.ic_banking
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_account_cards
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_account_no_cards
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_accounts
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_cards
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_confirm_identity
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_empty_body
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_empty_confirmed_body
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_empty_review_body
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_empty_title
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_loading
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_account
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_another_account
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_card
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_history
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_send
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_show_review
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_title
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_transfer
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatus
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun OverviewRoute(
    miniApps: List<MiniAppAppearance>,
    modifier: Modifier = Modifier,
    viewModel: OverviewViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    OverviewScreen(
        state = state,
        miniApps = miniApps,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        contentError = overlays.contentError,
        onRetry = viewModel::onContentRetry,
    )
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun OverviewScreen(
    state: OverviewUiState,
    miniApps: List<MiniAppAppearance>,
    onIntent: (OverviewIntent) -> Unit,
    modifier: Modifier = Modifier,
    contentError: ContentError? = null,
    onRetry: () -> Unit = {},
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.overview_title),
        modifier = modifier,
        actions = { SettingsButton(onClick = { onIntent(OverviewIntent.SettingsClicked) }) },
        floatingActionButton = {
            if (contentError == null && !state.isLoading && !state.isEmpty) {
                Row(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
                    if (state.canTransfer) {
                        PlazaButton(
                            text = stringResource(Res.string.overview_transfer),
                            onClick = { onIntent(OverviewIntent.TransferClicked) },
                            style = PlazaButtonStyle.Secondary,
                        )
                    }
                    PlazaButton(
                        text = stringResource(Res.string.overview_send),
                        onClick = { onIntent(OverviewIntent.SendClicked) },
                    )
                }
            }
        },
    ) { contentPadding ->
        val appearanceById = remember(miniApps) { miniApps.associateBy { it.id } }
        val sides = PaddingValues(
            start = contentPadding.calculateStartPadding(LayoutDirection.Ltr),
            end = contentPadding.calculateEndPadding(LayoutDirection.Ltr),
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding() + FabHeightWithMargin,
            ),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        ) {
            // The mini-apps are there in every state: this is the only way to them (ADR-041).
            val shortcuts = { shortcuts(state.miniApps, appearanceById, onIntent, sides) }
            when {
                contentError != null -> {
                    shortcuts()
                    item(key = "error") { ContentErrorMessage(contentError, onRetry, MessagePadding) }
                }
                state.isLoading -> {
                    item(key = "cards-loading") { LoadingCard(Modifier.padding(sides)) }
                    shortcuts()
                    items(LOADING_ROWS) {
                        SkeletonCard(SkeletonRowLines, Modifier.padding(sides).clearAndSetSemantics {})
                    }
                }
                state.isEmpty -> {
                    shortcuts()
                    item(key = "no-accounts") { NoAccounts(state.identity, onIntent) }
                }
                else -> {
                    cards(state.cards, onIntent, sides)
                    shortcuts()
                    accounts(state, onIntent, sides)
                }
            }
        }
    }
}

private fun LazyListScope.shortcuts(
    items: List<MiniAppItem>,
    appearanceById: Map<String, MiniAppAppearance>,
    onIntent: (OverviewIntent) -> Unit,
    sides: PaddingValues,
) {
    item(key = "mini-apps") {
        // Edge to edge like the cards: on a narrow screen the last one is cut off and says "scroll me".
        LazyRow(modifier = Modifier.fillMaxWidth(), contentPadding = sides) {
            items(items, key = { it.id }) { item ->
                MiniAppShortcut(
                    appearance = appearanceById.requireAppearance(item),
                    onClick = { onIntent(OverviewIntent.MiniAppClicked(item.id)) },
                    badge = item.badge,
                )
            }
        }
    }
}

/** Like a missing `entry<…>`: a mini-app the assembler gave no appearance is a wiring bug, so it fails loudly. */
private fun Map<String, MiniAppAppearance>.requireAppearance(item: MiniAppItem): MiniAppAppearance =
    requireNotNull(get(item.id)) { "No MiniAppAppearance for mini-app '${item.id}': pass it to bankingEntries()" }

private fun LazyListScope.cards(cards: List<OverviewCard>, onIntent: (OverviewIntent) -> Unit, sides: PaddingValues) {
    if (cards.isEmpty()) return
    item(key = "cards-header") {
        SectionHeader(stringResource(Res.string.overview_cards), Modifier.padding(sides))
    }
    item(key = "cards") {
        // Edge to edge, so the next card peeks in from the side and says "scroll me".
        LazyRow(contentPadding = sides, horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.sm)) {
            items(cards, key = { it.face.id }) { card ->
                CardItem(card, onClick = { onIntent(OverviewIntent.CardClicked(card.face.id)) })
            }
        }
    }
}

private fun LazyListScope.accounts(state: OverviewUiState, onIntent: (OverviewIntent) -> Unit, sides: PaddingValues) {
    item(key = "accounts-header") {
        SectionHeader(stringResource(Res.string.overview_accounts), Modifier.padding(sides))
    }
    items(state.accounts, key = { it.id }) { account ->
        AccountItem(
            account = account,
            onClick = { onIntent(OverviewIntent.AccountClicked(account.id)) },
            modifier = Modifier.padding(sides),
        )
    }
    if (state.canOpenAccount) {
        item(key = "open-account") {
            TextButton(
                onClick = { onIntent(OverviewIntent.OpenAccountClicked) },
                modifier = Modifier.padding(sides),
            ) {
                Text(stringResource(Res.string.overview_open_another_account))
            }
        }
    }
}

/** Speaks for the whole loading screen; the rows under the mini-apps say nothing. */
@Composable
private fun LoadingCard(modifier: Modifier = Modifier) {
    val description = stringResource(Res.string.overview_loading)
    SkeletonCard(
        lines = SkeletonRowLines,
        modifier = modifier.height(LoadingCardHeight).clearAndSetSemantics { contentDescription = description },
    )
}

/** The first account comes from the identity check (ADR-037). */
@Composable
private fun NoAccounts(identity: IdentityStatus?, onIntent: (OverviewIntent) -> Unit) {
    StateMessage(
        title = stringResource(Res.string.overview_empty_title),
        body = stringResource(
            when (identity) {
                IdentityStatus.Unconfirmed, null -> Res.string.overview_empty_body
                IdentityStatus.InReview -> Res.string.overview_empty_review_body
                IdentityStatus.Confirmed -> Res.string.overview_empty_confirmed_body
            },
        ),
        contentPadding = MessagePadding,
        icon = painterResource(Res.drawable.ic_banking),
        action = {
            PlazaButton(
                text = stringResource(
                    when (identity) {
                        IdentityStatus.Unconfirmed, null -> Res.string.overview_confirm_identity
                        IdentityStatus.InReview -> Res.string.overview_show_review
                        IdentityStatus.Confirmed -> Res.string.overview_open_account
                    },
                ),
                onClick = { onIntent(OverviewIntent.OpenAccountClicked) },
            )
        },
    )
}

@Composable
private fun CardItem(card: OverviewCard, onClick: () -> Unit) {
    Column(Modifier.width(CardWidth), verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xxs)) {
        BankCardView(card.face, onClick = onClick, onClickLabel = stringResource(Res.string.overview_open_card))
        Text(
            text = "${card.accountName} · ${card.balance}",
            style = PlazaTheme.typography.caption,
            color = PlazaTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun AccountItem(account: AccountRow, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val subtitle = if (account.cardCount == 0) {
        stringResource(Res.string.overview_account_no_cards, account.iban)
    } else {
        pluralStringResource(Res.plurals.overview_account_cards, account.cardCount, account.iban, account.cardCount)
    }
    PlazaListRow(
        title = account.name,
        subtitle = subtitle,
        modifier = modifier,
        onClick = onClick,
        onClickLabel = stringResource(Res.string.overview_open_history),
        contentDescription = "${account.name}, ${account.balance}, $subtitle",
    ) {
        AmountText(
            formattedAmount = account.balance,
            direction = AmountDirection.Neutral,
            accessibilityLabel = account.balance,
        )
    }
}

private val CardWidth = 280.dp
private val FabHeightWithMargin = 80.dp
private val LoadingCardHeight = 180.dp
private val MessagePadding = PaddingValues(vertical = PlazaSpacing.xl)
private const val LOADING_ROWS = 3

private val previewMiniApps = listOf("split", "rates", "chat").map {
    MiniAppAppearance(id = it, title = Res.string.overview_title, icon = Res.drawable.ic_banking)
}
private val previewItems = listOf(MiniAppItem("split"), MiniAppItem("rates"), MiniAppItem("chat", badge = 3))

private val previewState = OverviewUiState(
    isLoading = false,
    miniApps = previewItems,
    cards = listOf(
        OverviewCard(previewFace, "Everyday", "₴ 48 210,50"),
        OverviewCard(
            previewFace.copy(id = "mc", networkKey = "mastercard", number = "•••• 1937"),
            "Travel",
            "€ 1 640,00",
        ),
    ),
    accounts = listOf(
        AccountRow("a", "Everyday", "UA90 … 6789", "₴ 48 210,50", "UAH", cardCount = 1),
        AccountRow("b", "Travel", "UA37 … 4567", "€ 1 640,00", "EUR", cardCount = 1),
        AccountRow("c", "Savings", "UA21 … 6001", "₴ 155 000,00", "UAH", cardCount = 0),
    ),
    canOpenAccount = true,
)

@Preview
@Composable
private fun OverviewDarkPreview() {
    PlazaTheme(darkTheme = true) { OverviewScreen(previewState, previewMiniApps, onIntent = {}) }
}

@Preview
@Composable
private fun OverviewLightPreview() {
    PlazaTheme(darkTheme = false) { OverviewScreen(previewState, previewMiniApps, onIntent = {}) }
}

@Preview
@Composable
private fun OverviewEmptyPreview() {
    PlazaTheme(darkTheme = false) {
        OverviewScreen(OverviewUiState(isLoading = false, miniApps = previewItems), previewMiniApps, onIntent = {})
    }
}

@Preview
@Composable
private fun OverviewLoadingPreview() {
    PlazaTheme(darkTheme = true) {
        OverviewScreen(OverviewUiState(miniApps = previewItems), previewMiniApps, onIntent = {})
    }
}
