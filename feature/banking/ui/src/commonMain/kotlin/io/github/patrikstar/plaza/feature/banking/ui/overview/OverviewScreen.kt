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
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.MiniAppAppearance
import io.github.patrikstar.plaza.core.designsystem.component.MiniAppShortcut
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaGroupedRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaRowGroup
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.component.TintTile
import io.github.patrikstar.plaza.core.designsystem.overlay.ContentErrorMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTint
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.ContentError
import io.github.patrikstar.plaza.feature.banking.presentation.history.HistoryItem
import io.github.patrikstar.plaza.feature.banking.presentation.history.TransactionKindUi
import io.github.patrikstar.plaza.feature.banking.presentation.overview.AccountRow
import io.github.patrikstar.plaza.feature.banking.presentation.overview.MiniAppItem
import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewCard
import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewIntent
import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewUiState
import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewViewModel
import io.github.patrikstar.plaza.feature.banking.presentation.overview.PartOfDay
import io.github.patrikstar.plaza.feature.banking.presentation.overview.RecentTransaction
import io.github.patrikstar.plaza.feature.banking.ui.card.BankCardView
import io.github.patrikstar.plaza.feature.banking.ui.card.CardAccount
import io.github.patrikstar.plaza.feature.banking.ui.card.previewFace
import io.github.patrikstar.plaza.feature.banking.ui.currencySymbol
import io.github.patrikstar.plaza.feature.banking.ui.currencyTint
import io.github.patrikstar.plaza.feature.banking.ui.recentSubtitle
import io.github.patrikstar.plaza.feature.banking.ui.resources.Res
import io.github.patrikstar.plaza.feature.banking.ui.resources.history_open_payment
import io.github.patrikstar.plaza.feature.banking.ui.resources.ic_banking
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_account_cards
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_account_no_cards
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_accounts
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_confirm_identity
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_empty_body
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_empty_confirmed_body
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_empty_review_body
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_empty_title
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_greeting_afternoon
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_greeting_evening
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_greeting_morning
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_loading
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_account
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_another_account
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_card
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_history
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_settings
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_recent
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

    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(OverviewIntent.Resumed)
        onPauseOrDispose { }
    }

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
        title = state.firstName.orEmpty(),
        modifier = modifier,
        appBar = PlazaAppBar.Personal(
            fullName = state.userName,
            greeting = greeting(state.partOfDay),
            onClickLabel = stringResource(Res.string.overview_open_settings),
            onClick = { onIntent(OverviewIntent.SettingsClicked) },
        ),
        actionBar = if (contentError == null && !state.isLoading && !state.isEmpty) {
            {
                if (state.canTransfer) {
                    PlazaButton(
                        text = stringResource(Res.string.overview_transfer),
                        onClick = { onIntent(OverviewIntent.TransferClicked) },
                        style = PlazaButtonStyle.Secondary,
                        modifier = Modifier.weight(1f),
                    )
                }
                PlazaButton(
                    text = stringResource(Res.string.overview_send),
                    onClick = { onIntent(OverviewIntent.SendClicked) },
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            null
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
                bottom = contentPadding.calculateBottomPadding(),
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
                    recent(state.recent, onIntent, sides)
                }
            }
        }
    }
}

@Composable
private fun greeting(partOfDay: PartOfDay): String = stringResource(
    when (partOfDay) {
        PartOfDay.Morning -> Res.string.overview_greeting_morning
        PartOfDay.Afternoon -> Res.string.overview_greeting_afternoon
        PartOfDay.Evening -> Res.string.overview_greeting_evening
    },
)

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
    item(key = "accounts") {
        PlazaRowGroup(state.accounts, Modifier.padding(sides)) { account ->
            AccountItem(account, onClick = { onIntent(OverviewIntent.AccountClicked(account.id)) })
        }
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

private fun LazyListScope.recent(
    transactions: List<RecentTransaction>,
    onIntent: (OverviewIntent) -> Unit,
    sides: PaddingValues,
) {
    if (transactions.isEmpty()) return
    item(key = "recent-header") {
        SectionHeader(stringResource(Res.string.overview_recent), Modifier.padding(sides))
    }
    item(key = "recent") {
        PlazaRowGroup(transactions, Modifier.padding(sides)) { recent ->
            RecentItem(recent, onClick = { onIntent(OverviewIntent.RecentClicked(recent.transaction.id)) })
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
    BankCardView(
        face = card.face,
        modifier = Modifier.width(CardWidth),
        account = CardAccount(card.accountName, card.balance),
        onClick = onClick,
        onClickLabel = stringResource(Res.string.overview_open_card),
    )
}

@Composable
private fun AccountItem(account: AccountRow, onClick: () -> Unit) {
    val subtitle = if (account.cardCount == 0) {
        stringResource(Res.string.overview_account_no_cards, account.iban)
    } else {
        pluralStringResource(Res.plurals.overview_account_cards, account.cardCount, account.iban, account.cardCount)
    }
    PlazaGroupedRow(
        title = account.name,
        subtitle = subtitle,
        onClick = onClick,
        onClickLabel = stringResource(Res.string.overview_open_history),
        contentDescription = "${account.name}, ${account.balance}, $subtitle",
        leading = {
            TintTile(symbol = currencySymbol(account.currencyCode), tint = currencyTint(account.currencyCode))
        },
    ) {
        AmountText(
            formattedAmount = account.balance,
            direction = AmountDirection.Neutral,
            accessibilityLabel = account.balance,
        )
    }
}

@Composable
private fun RecentItem(recent: RecentTransaction, onClick: () -> Unit) {
    val item = recent.transaction
    val subtitle = recentSubtitle(recent)
    PlazaGroupedRow(
        title = item.title,
        subtitle = subtitle,
        onClick = onClick,
        onClickLabel = stringResource(
            if (item.paymentId != null) Res.string.history_open_payment else Res.string.overview_open_history,
        ),
        contentDescription = "${item.title}, $subtitle, ${item.amount}",
        leading = { TintTile(item.title) },
    ) {
        AmountText(
            formattedAmount = item.amount,
            direction = if (item.isIncoming) AmountDirection.Positive else AmountDirection.Neutral,
            accessibilityLabel = item.amount,
        )
    }
}

private val CardWidth = 304.dp
private val LoadingCardHeight = 180.dp
private val MessagePadding = PaddingValues(vertical = PlazaSpacing.xl)
private const val LOADING_ROWS = 3

private val previewMiniApps = listOf("split", "rates", "chat").map {
    MiniAppAppearance(
        id = it,
        title = Res.string.overview_title,
        icon = Res.drawable.ic_banking,
        tint = PlazaTint.of(it),
    )
}
private val previewItems = listOf(MiniAppItem("split"), MiniAppItem("rates"), MiniAppItem("chat", badge = 3))

private val previewState = OverviewUiState(
    isLoading = false,
    userName = "Olena Koval",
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
    recent = listOf(
        RecentTransaction(
            accountId = "a",
            day = HistoryItem.DayHeader(2026, 12, 22, isToday = false, isYesterday = true),
            transaction = HistoryItem.Transaction(
                id = "1",
                title = "Green Basket",
                kind = TransactionKindUi.CardPayment,
                amount = "−₴ 245,00",
                isIncoming = false,
                cardLast4 = "4821",
                hour = 18,
                minute = 29,
            ),
        ),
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
