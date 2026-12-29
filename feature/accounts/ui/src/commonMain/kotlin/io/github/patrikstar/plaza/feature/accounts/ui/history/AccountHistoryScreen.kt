package io.github.patrikstar.plaza.feature.accounts.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountSize
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.LoadErrorMessage
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaChipRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaRoundButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SectionMessage
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.TintTile
import io.github.patrikstar.plaza.core.designsystem.component.pullToRefresh
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.MessageDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.accounts.api.AccountsRoute
import io.github.patrikstar.plaza.feature.accounts.presentation.history.AccountHistoryDialog
import io.github.patrikstar.plaza.feature.accounts.presentation.history.AccountHistoryIntent
import io.github.patrikstar.plaza.feature.accounts.presentation.history.AccountHistoryUiState
import io.github.patrikstar.plaza.feature.accounts.presentation.history.AccountHistoryViewModel
import io.github.patrikstar.plaza.feature.accounts.presentation.history.HistoryFilter
import io.github.patrikstar.plaza.feature.accounts.presentation.history.HistoryItem
import io.github.patrikstar.plaza.feature.accounts.presentation.history.SavingsUi
import io.github.patrikstar.plaza.feature.accounts.presentation.history.TransactionKindUi
import io.github.patrikstar.plaza.feature.accounts.presentation.history.TransactionStatusUi
import io.github.patrikstar.plaza.feature.accounts.ui.dayHeaderText
import io.github.patrikstar.plaza.feature.accounts.ui.resources.Res
import io.github.patrikstar.plaza.feature.accounts.ui.resources.account_closed_on
import io.github.patrikstar.plaza.feature.accounts.ui.resources.close_account
import io.github.patrikstar.plaza.feature.accounts.ui.resources.close_account_body
import io.github.patrikstar.plaza.feature.accounts.ui.resources.close_account_confirm
import io.github.patrikstar.plaza.feature.accounts.ui.resources.close_account_loan_body
import io.github.patrikstar.plaza.feature.accounts.ui.resources.close_account_loan_title
import io.github.patrikstar.plaza.feature.accounts.ui.resources.close_account_not_empty_body
import io.github.patrikstar.plaza.feature.accounts.ui.resources.close_account_not_empty_title
import io.github.patrikstar.plaza.feature.accounts.ui.resources.close_account_pending_body
import io.github.patrikstar.plaza.feature.accounts.ui.resources.close_account_pending_title
import io.github.patrikstar.plaza.feature.accounts.ui.resources.close_account_savings_body
import io.github.patrikstar.plaza.feature.accounts.ui.resources.close_account_savings_title
import io.github.patrikstar.plaza.feature.accounts.ui.resources.close_account_title
import io.github.patrikstar.plaza.feature.accounts.ui.resources.close_savings_body
import io.github.patrikstar.plaza.feature.accounts.ui.resources.history_balance
import io.github.patrikstar.plaza.feature.accounts.ui.resources.history_empty_body
import io.github.patrikstar.plaza.feature.accounts.ui.resources.history_empty_title
import io.github.patrikstar.plaza.feature.accounts.ui.resources.history_error
import io.github.patrikstar.plaza.feature.accounts.ui.resources.history_filter_all
import io.github.patrikstar.plaza.feature.accounts.ui.resources.history_filter_in
import io.github.patrikstar.plaza.feature.accounts.ui.resources.history_filter_out
import io.github.patrikstar.plaza.feature.accounts.ui.resources.history_loading
import io.github.patrikstar.plaza.feature.accounts.ui.resources.history_open_payment
import io.github.patrikstar.plaza.feature.accounts.ui.resources.history_transfer
import io.github.patrikstar.plaza.feature.accounts.ui.resources.ic_search
import io.github.patrikstar.plaza.feature.accounts.ui.resources.kind_card_payment
import io.github.patrikstar.plaza.feature.accounts.ui.resources.savings_earned
import io.github.patrikstar.plaza.feature.accounts.ui.resources.savings_paid_on
import io.github.patrikstar.plaza.feature.accounts.ui.resources.savings_rate
import io.github.patrikstar.plaza.feature.accounts.ui.resources.search_empty_body
import io.github.patrikstar.plaza.feature.accounts.ui.resources.search_empty_title
import io.github.patrikstar.plaza.feature.accounts.ui.resources.search_open
import io.github.patrikstar.plaza.feature.accounts.ui.transactionSubtitle
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
public fun AccountHistoryRoute(
    route: AccountsRoute.AccountHistory,
    modifier: Modifier = Modifier,
    viewModel: AccountHistoryViewModel =
        koinViewModel(key = "${route.accountId}/${route.cardId}") { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()
    val history = viewModel.history.collectAsLazyPagingItems()

    AccountHistoryScreen(
        state = state,
        history = history,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        refresh = viewModel.pullToRefresh(overlays, isEnabled = !state.isLoading && !state.isSearching),
    )
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            if (dialog is AccountHistoryDialog) CloseDialog(dialog, viewModel::onIntent, onDismiss)
        },
    )
}

@Composable
private fun CloseDialog(
    dialog: AccountHistoryDialog,
    onIntent: (AccountHistoryIntent) -> Unit,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        is AccountHistoryDialog.ConfirmClose -> ConfirmDialog(
            title = stringResource(Res.string.close_account_title, dialog.accountName),
            body = stringResource(Res.string.close_account_body),
            confirmText = stringResource(Res.string.close_account_confirm),
            onConfirm = { onIntent(AccountHistoryIntent.CloseConfirmed) },
            onDismiss = onDismiss,
            isDestructive = true,
        )
        is AccountHistoryDialog.ConfirmCloseSavings -> ConfirmDialog(
            title = stringResource(Res.string.close_account_title, dialog.accountName),
            body = stringResource(Res.string.close_savings_body, dialog.toAccountName),
            confirmText = stringResource(Res.string.close_account_confirm),
            onConfirm = { onIntent(AccountHistoryIntent.CloseConfirmed) },
            onDismiss = onDismiss,
            isDestructive = true,
        )
        AccountHistoryDialog.SavingsOpen -> MessageDialog(
            title = stringResource(Res.string.close_account_savings_title),
            body = stringResource(Res.string.close_account_savings_body),
            onDismiss = onDismiss,
        )
        AccountHistoryDialog.LoanOpen -> MessageDialog(
            title = stringResource(Res.string.close_account_loan_title),
            body = stringResource(Res.string.close_account_loan_body),
            onDismiss = onDismiss,
        )
        AccountHistoryDialog.NotEmpty -> MessageDialog(
            title = stringResource(Res.string.close_account_not_empty_title),
            body = stringResource(Res.string.close_account_not_empty_body),
            onDismiss = onDismiss,
        )
        AccountHistoryDialog.PaymentPending -> MessageDialog(
            title = stringResource(Res.string.close_account_pending_title),
            body = stringResource(Res.string.close_account_pending_body),
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun historyTitle(state: AccountHistoryUiState): String {
    val last4 = state.cardLast4 ?: return state.accountName
    return state.cardName?.let { "$it · $last4" } ?: stringResource(Res.string.kind_card_payment, last4)
}

@Composable
internal fun AccountHistoryScreen(
    state: AccountHistoryUiState,
    history: LazyPagingItems<HistoryItem>,
    onIntent: (AccountHistoryIntent) -> Unit,
    modifier: Modifier = Modifier,
    refresh: PullToRefresh? = null,
) {
    PlazaScreenScaffold(
        title = historyTitle(state),
        modifier = modifier,
        refresh = refresh,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(AccountHistoryIntent.BackClicked) },
        actions = {
            if (!state.isSearching && !state.isLoading) {
                PlazaRoundButton(
                    icon = painterResource(Res.drawable.ic_search),
                    contentDescription = stringResource(Res.string.search_open),
                    onClick = { onIntent(AccountHistoryIntent.SearchClicked) },
                )
            }
        },
        searchField = if (state.isSearching) ({ HistorySearchField(state, onIntent) }) else null,
        actionBar = if (state.canTransfer && !state.isSearching) {
            {
                PlazaButton(
                    text = stringResource(Res.string.history_transfer),
                    onClick = { onIntent(AccountHistoryIntent.TransferClicked) },
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            null
        },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.history_loading), contentPadding) {
                SkeletonCard(SkeletonRowLines, Modifier.height(120.dp))
                repeat(4) { SkeletonCard(SkeletonRowLines) }
            }
        } else if (state.isSearching) {
            SearchContent(state, history, onIntent, contentPadding)
        } else {
            HistoryContent(state, history, onIntent, contentPadding)
        }
    }
    state.amountForm?.let { AmountSheet(it, canClear = state.amountRange != null, onIntent) }
    // The system's back does what the arrow does: the search closes first.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.isSearching,
        onBackCompleted = { onIntent(AccountHistoryIntent.BackClicked) },
    )
}

/** The chips stay in place above the results. Every new query starts from its newest result. */
@Composable
private fun SearchContent(
    state: AccountHistoryUiState,
    history: LazyPagingItems<HistoryItem>,
    onIntent: (AccountHistoryIntent) -> Unit,
    contentPadding: PaddingValues,
) {
    val start = contentPadding.calculateStartPadding(LayoutDirection.Ltr)
    val end = contentPadding.calculateEndPadding(LayoutDirection.Ltr)
    val listState = rememberSaveable(
        state.searchText,
        state.filter,
        state.period,
        state.amountRange,
        saver = LazyListState.Saver,
    ) { LazyListState() }
    Column(Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding()).imePadding()) {
        Box(Modifier.padding(start = start, end = end, bottom = PlazaSpacing.xs)) {
            PlazaChipRow {
                if (state.cardLast4 ==
                    null
                ) {
                    FilterChips(state.filter) { onIntent(AccountHistoryIntent.FilterSelected(it)) }
                }
                PeriodChip(state.period, onIntent)
                AmountChip(state, onIntent)
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = start, end = end, bottom = contentPadding.calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        ) {
            transactions(history, onIntent, isSearch = state.isNarrowed)
        }
    }
}

@Composable
private fun HistoryContent(
    state: AccountHistoryUiState,
    history: LazyPagingItems<HistoryItem>,
    onIntent: (AccountHistoryIntent) -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(LayoutDirection.Ltr),
            top = contentPadding.calculateTopPadding(),
            end = contentPadding.calculateEndPadding(LayoutDirection.Ltr),
            bottom = contentPadding.calculateBottomPadding(),
        ),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        if (state.cardLast4 == null) {
            item(key = "balance") { BalanceCard(state, onIntent) }
            item(key = "filters") { Filters(state.filter) { onIntent(AccountHistoryIntent.FilterSelected(it)) } }
        }
        transactions(history, onIntent)
    }
}

/** The pages, then what the next page is doing: loading, failed (retry), or nothing more. */
private fun LazyListScope.transactions(
    history: LazyPagingItems<HistoryItem>,
    onIntent: (AccountHistoryIntent) -> Unit,
    isSearch: Boolean = false,
) {
    when (history.loadState.refresh) {
        is LoadState.Loading -> if (history.itemCount == 0) {
            items(count = SKELETON_ROWS, key = { "skeleton-$it" }) { SkeletonCard(SkeletonRowLines) }
            return
        }
        is LoadState.Error -> {
            item(key = "refresh-error") { LoadError(onRetry = history::retry) }
            return
        }
        // Paging reports the end of the list on `append` only, never on `refresh`.
        is LoadState.NotLoading -> if (history.loadState.append.endOfPaginationReached && history.itemCount == 0) {
            item(key = "empty") { if (isSearch) NothingFound() else Empty() }
            return
        }
    }
    items(
        count = history.itemCount,
        key = history.itemKey { it.key },
        contentType = history.itemContentType { it::class.simpleName },
    ) { index ->
        when (val item = history[index]) {
            is HistoryItem.DayHeader -> SectionHeader(dayHeaderText(item))
            is HistoryItem.Transaction -> TransactionRow(item, onIntent)
            // A placeholder while its page loads: placeholders are off, so only briefly after a reload.
            null -> SkeletonCard(SkeletonRowLines)
        }
    }
    when (history.loadState.append) {
        is LoadState.Loading -> item(key = "append-loading") {
            Box(Modifier.fillMaxWidth().padding(PlazaSpacing.md), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is LoadState.Error -> item(key = "append-error") { LoadError(onRetry = history::retry) }
        is LoadState.NotLoading -> Unit
    }
}

@Composable
private fun BalanceCard(state: AccountHistoryUiState, onIntent: (AccountHistoryIntent) -> Unit) {
    PlazaCard(Modifier.fillMaxWidth()) {
        Text(
            stringResource(Res.string.history_balance),
            style = PlazaTheme.typography.caption,
            color = PlazaTheme.colors.textSecondary,
        )
        AmountText(
            formattedAmount = state.balance,
            direction = AmountDirection.Neutral,
            accessibilityLabel = "${stringResource(Res.string.history_balance)} ${state.balance}",
            size = AmountSize.Hero,
        )
        // To copy and give to whoever pays me.
        if (state.iban.isNotEmpty()) {
            SelectionContainer {
                Text(state.iban, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
            }
        }
        state.savings?.let { SavingsTerms(it) }
        state.closedOn?.let { day ->
            Text(
                stringResource(Res.string.account_closed_on, dayHeaderText(day)),
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.textSecondary,
            )
        }
        if (state.canClose) {
            TextButton(
                onClick = { onIntent(AccountHistoryIntent.CloseClicked) },
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(stringResource(Res.string.close_account), color = PlazaTheme.colors.textSecondary)
            }
        }
    }
}

@Composable
private fun SavingsTerms(savings: SavingsUi) {
    listOf(
        stringResource(Res.string.savings_rate, savings.rate),
        stringResource(Res.string.savings_earned, savings.earned),
        stringResource(Res.string.savings_paid_on, dayHeaderText(savings.paidOn)),
    ).forEach { line ->
        Text(line, style = PlazaTheme.typography.body, color = PlazaTheme.colors.textSecondary)
    }
}

@Composable
private fun Filters(selected: HistoryFilter, onSelect: (HistoryFilter) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) { FilterChips(selected, onSelect) }
}

@Composable
private fun FilterChips(selected: HistoryFilter, onSelect: (HistoryFilter) -> Unit) {
    HistoryFilter.entries.forEach { filter ->
        PlazaFilterChip(
            selected = filter == selected,
            onClick = { onSelect(filter) },
            label = {
                Text(
                    stringResource(
                        when (filter) {
                            HistoryFilter.All -> Res.string.history_filter_all
                            HistoryFilter.MoneyIn -> Res.string.history_filter_in
                            HistoryFilter.MoneyOut -> Res.string.history_filter_out
                        },
                    ),
                )
            },
        )
    }
}

/** Money in is green with a plus, money out keeps the text color with a minus: never color alone (ADR-010). */
@Composable
private fun TransactionRow(item: HistoryItem.Transaction, onIntent: (AccountHistoryIntent) -> Unit) {
    val subtitle = transactionSubtitle(item)
    val open = item.paymentId?.let(AccountHistoryIntent::PaymentClicked)
        ?: item.id.takeIf { item.kind == TransactionKindUi.CardPayment }?.let(AccountHistoryIntent::CardPaymentClicked)
    PlazaListRow(
        title = item.title,
        subtitle = subtitle,
        contentDescription = "${item.title}, $subtitle, ${item.amount}",
        leading = { TintTile(item.title) },
        onClick = open?.let { { onIntent(it) } },
        onClickLabel = open?.let { stringResource(Res.string.history_open_payment) },
    ) {
        AmountText(
            formattedAmount = item.amount,
            direction = if (item.isIncoming) AmountDirection.Positive else AmountDirection.Neutral,
            accessibilityLabel = item.amount,
        )
    }
}

@Composable
private fun LoadError(onRetry: () -> Unit) = LoadErrorMessage(stringResource(Res.string.history_error), onRetry)

@Composable
private fun Empty() {
    SectionMessage(stringResource(Res.string.history_empty_title), stringResource(Res.string.history_empty_body))
}

@Composable
private fun NothingFound() {
    SectionMessage(stringResource(Res.string.search_empty_title), stringResource(Res.string.search_empty_body))
}

private const val SKELETON_ROWS = 6

@Preview
@Composable
private fun TransactionRowPreview() {
    PlazaTheme(darkTheme = true) {
        Column(verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
            SectionHeader("Today")
            TransactionRow(
                HistoryItem.Transaction(
                    "1",
                    "Green Basket",
                    TransactionKindUi.CardPayment,
                    "−₴ 245,00",
                    false,
                    "4821",
                    14,
                    5,
                ),
                onIntent = {},
            )
            TransactionRow(
                HistoryItem.Transaction("2", "Plaza Labs", TransactionKindUi.Income, "+₴ 62 000,00", true, null, 10, 0),
                onIntent = {},
            )
            TransactionRow(
                HistoryItem.Transaction(
                    "3",
                    "Olena Kovalenko",
                    TransactionKindUi.PaymentOut,
                    "−₴ 1 200,00",
                    false,
                    null,
                    9,
                    41,
                    paymentId = "p1",
                    paymentStatus = TransactionStatusUi.Pending,
                ),
                onIntent = {},
            )
        }
    }
}

@Preview
@Composable
private fun BalanceCardPreview() {
    PlazaTheme(darkTheme = false) {
        Column {
            BalanceCard(
                AccountHistoryUiState(
                    isLoading = false,
                    accountName = "Regular account",
                    iban = "UA90 3052 9929 9000 4149 1234 5678 9",
                    balance = "₴ 48 210,50",
                ),
                onIntent = {},
            )
            Filters(HistoryFilter.MoneyOut) {}
            BalanceCard(
                AccountHistoryUiState(
                    isLoading = false,
                    accountName = "Savings",
                    balance = "₴ 25 400,00",
                    canClose = true,
                    savings = SavingsUi(
                        rate = "10%",
                        earned = "₴ 132,19",
                        paidOn = HistoryItem.DayHeader(2027, 1, 1, isToday = false, isYesterday = false),
                    ),
                ),
                onIntent = {},
            )
        }
    }
}
