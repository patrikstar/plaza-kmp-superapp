package io.github.patrikstar.plaza.feature.banking.ui.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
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
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaGroupedRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaRowGroup
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.component.TintTile
import io.github.patrikstar.plaza.core.designsystem.component.pullToRefresh
import io.github.patrikstar.plaza.core.designsystem.overlay.ContentErrorMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTint
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.ContentError
import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.feature.accounts.presentation.history.HistoryItem
import io.github.patrikstar.plaza.feature.accounts.presentation.history.RecentTransaction
import io.github.patrikstar.plaza.feature.accounts.presentation.history.TransactionKindUi
import io.github.patrikstar.plaza.feature.accounts.ui.history.RecentTransactionRow
import io.github.patrikstar.plaza.feature.banking.presentation.overview.LoanApplicationItem
import io.github.patrikstar.plaza.feature.banking.presentation.overview.LoanItem
import io.github.patrikstar.plaza.feature.banking.presentation.overview.LoanItemStatus
import io.github.patrikstar.plaza.feature.banking.presentation.overview.MiniAppItem
import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewIntent
import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewSlide
import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewUiState
import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewViewModel
import io.github.patrikstar.plaza.feature.banking.presentation.overview.PartOfDay
import io.github.patrikstar.plaza.feature.banking.presentation.overview.SavingsItem
import io.github.patrikstar.plaza.feature.banking.ui.resources.Res
import io.github.patrikstar.plaza.feature.banking.ui.resources.closed_accounts_title
import io.github.patrikstar.plaza.feature.banking.ui.resources.ic_banking
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_application
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_application_offer
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_application_pending
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_confirm_identity
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_empty_body
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_empty_confirmed_body
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_empty_review_body
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_empty_title
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_get_loan
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_get_loan_body
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_greeting_afternoon
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_greeting_evening
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_greeting_morning
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_loading
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_loan
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_loan_next
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_loan_overdue
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_loan_today
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_account
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_application
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_history
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_loan
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_profile
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_savings
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_savings_body
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_products
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_recent_account
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_recent_account_empty
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_recent_card
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_recent_card_empty
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_savings_rate
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_send
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_show_all
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_show_review
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_title
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_transfer
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatus
import org.jetbrains.compose.resources.painterResource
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
        refresh = viewModel.pullToRefresh(overlays, isEnabled = !state.isLoading),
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
    refresh: PullToRefresh? = null,
) {
    // Up here and not in the list: what is under the slider and the buttons follow the page in front.
    // The pager reads its count and its pages from this one state: the list recomposes its items later than this screen,
    // so pages handed over as a plain list would be out of date when an account is opened, and the pager would crash.
    val slides = rememberUpdatedState(state.slides)
    val pagerState = rememberPagerState { slides.value.size }
    val inFront = state.slides.getOrNull(pagerState.currentPage)
    if (!state.isLoading && !state.isEmpty) FollowSlides(pagerState, state.slides)

    PlazaScreenScaffold(
        title = state.firstName.orEmpty(),
        modifier = modifier,
        refresh = refresh,
        appBar = PlazaAppBar.Personal(
            greeting = greeting(state.partOfDay),
            onClickLabel = stringResource(Res.string.overview_open_profile),
            onClick = { onIntent(OverviewIntent.ProfileClicked) },
        ),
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
                    if (state.hasClosedAccounts) closedAccounts(onIntent)
                }
                else -> {
                    item(key = "slides") { OverviewSlider(pagerState, slides, sides, onIntent) }
                    item(key = "payments") {
                        PaymentButtons(state.canTransfer, inFront?.accountId, onIntent, Modifier.padding(sides))
                    }
                    products(state, onIntent, sides)
                    shortcuts()
                    if (inFront != null) recent(inFront, onIntent, sides)
                    if (state.hasClosedAccounts) closedAccounts(onIntent)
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

/** Right under the money they move. */
@Composable
private fun PaymentButtons(
    canTransfer: Boolean,
    accountId: String?,
    onIntent: (OverviewIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = PlazaSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        if (canTransfer) {
            PlazaButton(
                text = stringResource(Res.string.overview_transfer),
                onClick = { onIntent(OverviewIntent.TransferClicked(accountId)) },
                style = PlazaButtonStyle.Secondary,
                modifier = Modifier.weight(1f),
            )
        }
        PlazaButton(
            text = stringResource(Res.string.overview_send),
            onClick = { onIntent(OverviewIntent.SendClicked(accountId)) },
            modifier = Modifier.weight(1f),
        )
    }
}

/** Under the slider: the savings and loans I have, then the ways to more of them (ADR-055). */
private fun LazyListScope.products(state: OverviewUiState, onIntent: (OverviewIntent) -> Unit, sides: PaddingValues) {
    val rows = buildList<@Composable () -> Unit> {
        state.savings.forEach { item ->
            add { SavingsRow(item, onClick = { onIntent(OverviewIntent.SavingsClicked(item.accountId)) }) }
        }
        state.loans.forEach { item ->
            add { LoanRow(item, onClick = { onIntent(OverviewIntent.LoanClicked(item.id)) }) }
        }
        state.loanApplications.forEach { item ->
            add {
                LoanApplicationRow(item, onClick = { onIntent(OverviewIntent.LoanApplicationClicked(item.id)) })
            }
        }
        if (state.canOpenSavings) {
            add {
                NewProductRow(
                    title = stringResource(Res.string.overview_open_savings),
                    body = stringResource(Res.string.overview_open_savings_body),
                    onClick = { onIntent(OverviewIntent.OpenSavingsClicked) },
                )
            }
        }
        if (state.canGetLoan) {
            add {
                NewProductRow(
                    title = stringResource(Res.string.overview_get_loan),
                    body = stringResource(Res.string.overview_get_loan_body),
                    onClick = { onIntent(OverviewIntent.GetLoanClicked) },
                )
            }
        }
    }
    if (rows.isEmpty()) return
    item(key = "products-header") {
        SectionHeader(stringResource(Res.string.overview_products), Modifier.padding(sides))
    }
    item(key = "products") { PlazaRowGroup(rows, Modifier.padding(sides)) { row -> row() } }
}

/** The state in words, never color alone (ADR-010). */
@Composable
private fun LoanRow(item: LoanItem, onClick: () -> Unit) {
    val title = stringResource(Res.string.overview_loan)
    val state = when (item.status) {
        LoanItemStatus.OnSchedule ->
            stringResource(Res.string.overview_loan_next, item.due, PlazaStrings.shortDate(item.on))
        LoanItemStatus.DueToday -> stringResource(Res.string.overview_loan_today, item.due)
        LoanItemStatus.Overdue -> stringResource(Res.string.overview_loan_overdue, item.due)
    }
    PlazaGroupedRow(
        title = title,
        subtitle = state,
        onClick = onClick,
        onClickLabel = stringResource(Res.string.overview_open_loan),
        contentDescription = "$title, ${item.owed}, $state",
        leading = { TintTile("%", PlazaTint.of(title)) },
    ) {
        AmountText(
            formattedAmount = item.owed,
            direction = if (item.status ==
                LoanItemStatus.Overdue
            ) {
                AmountDirection.Negative
            } else {
                AmountDirection.Neutral
            },
            accessibilityLabel = item.owed,
        )
    }
}

@Composable
private fun LoanApplicationRow(item: LoanApplicationItem, onClick: () -> Unit) {
    val title = stringResource(Res.string.overview_application)
    val state = stringResource(
        if (item.isOffer) Res.string.overview_application_offer else Res.string.overview_application_pending,
    )
    PlazaGroupedRow(
        title = title,
        subtitle = state,
        onClick = onClick,
        onClickLabel = stringResource(Res.string.overview_open_application),
        contentDescription = "$title, ${item.amount}, $state",
        leading = { TintTile("%", PlazaTint.of(title)) },
    ) {
        AmountText(item.amount, AmountDirection.Neutral, accessibilityLabel = item.amount)
    }
}

@Composable
private fun SavingsRow(item: SavingsItem, onClick: () -> Unit) {
    val rate = stringResource(Res.string.overview_savings_rate, item.rate)
    PlazaGroupedRow(
        title = item.name,
        subtitle = rate,
        onClick = onClick,
        onClickLabel = stringResource(Res.string.overview_open_history),
        contentDescription = "${item.name}, $rate, ${item.balance}",
        leading = { TintTile(item.name) },
    ) {
        AmountText(
            formattedAmount = item.balance,
            direction = AmountDirection.Neutral,
            accessibilityLabel = item.balance,
        )
    }
}

@Composable
private fun NewProductRow(title: String, body: String, onClick: () -> Unit) {
    PlazaGroupedRow(
        title = title,
        subtitle = body,
        onClick = onClick,
        onClickLabel = title,
        contentDescription = "$title, $body",
        leading = { TintTile("+") },
    )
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

/** What happened last on the account in front, or what the card in front paid; nothing under a "+". */
private fun LazyListScope.recent(slide: OverviewSlide, onIntent: (OverviewIntent) -> Unit, sides: PaddingValues) {
    val transactions = slide.recent ?: return
    item(key = "recent-header") {
        Row(Modifier.padding(sides)) {
            SectionHeader(recentTitle(slide), Modifier.weight(1f).alignByBaseline())
            if (transactions.isNotEmpty()) {
                TextButton(
                    onClick = { onIntent(OverviewIntent.AllRecentClicked(slide.key)) },
                    modifier = Modifier.alignByBaseline(),
                ) {
                    Text(stringResource(Res.string.overview_show_all))
                }
            }
        }
    }
    item(key = "recent") {
        if (transactions.isEmpty()) {
            NothingRecent(slide, Modifier.padding(sides))
        } else {
            PlazaRowGroup(transactions, Modifier.padding(sides)) { recent ->
                RecentTransactionRow(
                    recent = recent,
                    onClick = { onIntent(OverviewIntent.RecentClicked(slide.key, recent.transaction.id)) },
                )
            }
        }
    }
}

/** At the very end: rarely needed, but nothing else leads to the history of a closed account. */
private fun LazyListScope.closedAccounts(onIntent: (OverviewIntent) -> Unit) {
    item(key = "closed-accounts") {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = { onIntent(OverviewIntent.ClosedAccountsClicked) }) {
                Text(stringResource(Res.string.closed_accounts_title), color = PlazaTheme.colors.textSecondary)
            }
        }
    }
}

@Composable
private fun recentTitle(slide: OverviewSlide): String = when (slide) {
    is OverviewSlide.Account -> stringResource(Res.string.overview_recent_account, slide.name)
    is OverviewSlide.Card -> stringResource(Res.string.overview_recent_card)
    OverviewSlide.OpenAccount, OverviewSlide.IssueCard -> ""
}

@Composable
private fun NothingRecent(slide: OverviewSlide, modifier: Modifier = Modifier) {
    PlazaCard(modifier.fillMaxWidth()) {
        Text(
            text = stringResource(
                if (slide is OverviewSlide.Card) {
                    Res.string.overview_recent_card_empty
                } else {
                    Res.string.overview_recent_account_empty
                },
            ),
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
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

private val LoadingCardHeight = 180.dp
private val MessagePadding = PaddingValues(vertical = PlazaSpacing.xl)
private const val LOADING_ROWS = 3

private val previewMiniApps = listOf("split", "rates", "budget").map {
    MiniAppAppearance(
        id = it,
        title = Res.string.overview_title,
        icon = Res.drawable.ic_banking,
        tint = PlazaTint.of(it),
    )
}
private val previewItems = listOf(MiniAppItem("split"), MiniAppItem("rates"), MiniAppItem("budget"))

private val previewRecent = listOf(
    RecentTransaction(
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
)

private val previewState = OverviewUiState(
    isLoading = false,
    userName = "Olena Koval",
    miniApps = previewItems,
    slides = listOf(
        OverviewSlide.Account("a", "Regular account", "UA90 … 6789", "₴ 48 210,50", "UAH", previewRecent),
        OverviewSlide.Account("b", "Currency account", "UA37 … 4567", "€ 1 640,00", "EUR", emptyList()),
        OverviewSlide.OpenAccount,
        OverviewSlide.Card(previewFace, "a", "Regular account", "UAH", previewRecent),
        OverviewSlide.IssueCard,
    ),
    savings = listOf(SavingsItem("s", "Savings", "10%", "₴ 25 400,00")),
    canOpenSavings = true,
    loans = listOf(
        LoanItem("l", "₴ 51 052,84", "₴ 5 673,58", DateUi(2027, 1, 5), LoanItemStatus.OnSchedule),
        LoanItem("o", "€ 820,00", "€ 174,60", DateUi(2026, 12, 5), LoanItemStatus.Overdue),
    ),
    loanApplications = listOf(LoanApplicationItem("a", "\$ 500,00", isOffer = true)),
    canGetLoan = true,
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
