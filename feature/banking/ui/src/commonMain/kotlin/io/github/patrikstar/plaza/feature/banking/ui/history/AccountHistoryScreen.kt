package io.github.patrikstar.plaza.feature.banking.ui.history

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountSize
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.banking.presentation.history.AccountHistoryIntent
import io.github.patrikstar.plaza.feature.banking.presentation.history.AccountHistoryUiState
import io.github.patrikstar.plaza.feature.banking.presentation.history.AccountHistoryViewModel
import io.github.patrikstar.plaza.feature.banking.presentation.history.HistoryFilter
import io.github.patrikstar.plaza.feature.banking.presentation.history.HistoryItem
import io.github.patrikstar.plaza.feature.banking.presentation.history.TransactionKindUi
import io.github.patrikstar.plaza.feature.banking.presentation.payment.PaymentStatusUi
import io.github.patrikstar.plaza.feature.banking.ui.dayHeaderText
import io.github.patrikstar.plaza.feature.banking.ui.resources.Res
import io.github.patrikstar.plaza.feature.banking.ui.resources.history_balance
import io.github.patrikstar.plaza.feature.banking.ui.resources.history_empty_body
import io.github.patrikstar.plaza.feature.banking.ui.resources.history_empty_title
import io.github.patrikstar.plaza.feature.banking.ui.resources.history_error
import io.github.patrikstar.plaza.feature.banking.ui.resources.history_filter_all
import io.github.patrikstar.plaza.feature.banking.ui.resources.history_filter_in
import io.github.patrikstar.plaza.feature.banking.ui.resources.history_filter_out
import io.github.patrikstar.plaza.feature.banking.ui.resources.history_loading
import io.github.patrikstar.plaza.feature.banking.ui.resources.history_open_payment
import io.github.patrikstar.plaza.feature.banking.ui.resources.history_retry
import io.github.patrikstar.plaza.feature.banking.ui.resources.history_transfer
import io.github.patrikstar.plaza.feature.banking.ui.transactionSubtitle
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
public fun AccountHistoryRoute(
    accountId: String,
    modifier: Modifier = Modifier,
    viewModel: AccountHistoryViewModel = koinViewModel(key = accountId) { parametersOf(accountId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()
    val history = viewModel.history.collectAsLazyPagingItems()

    AccountHistoryScreen(state = state, history = history, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun AccountHistoryScreen(
    state: AccountHistoryUiState,
    history: LazyPagingItems<HistoryItem>,
    onIntent: (AccountHistoryIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = state.accountName,
        modifier = modifier,
        onBack = { onIntent(AccountHistoryIntent.BackClicked) },
        floatingActionButton = {
            if (state.canTransfer) {
                PlazaButton(
                    text = stringResource(Res.string.history_transfer),
                    onClick = { onIntent(AccountHistoryIntent.TransferClicked) },
                )
            }
        },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.history_loading), contentPadding) {
                SkeletonCard(SkeletonRowLines, Modifier.height(120.dp))
                repeat(4) { SkeletonCard(SkeletonRowLines) }
            }
        } else {
            HistoryContent(state, history, onIntent, contentPadding)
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
            bottom = contentPadding.calculateBottomPadding() + FabHeightWithMargin,
        ),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        item(key = "balance") { BalanceCard(state) }
        item(key = "filters") { Filters(state.filter) { onIntent(AccountHistoryIntent.FilterSelected(it)) } }
        transactions(history, onIntent)
    }
}

/** The pages, then what the next page is doing: loading, failed (retry), or nothing more. */
private fun LazyListScope.transactions(
    history: LazyPagingItems<HistoryItem>,
    onIntent: (AccountHistoryIntent) -> Unit,
) {
    when (val refresh = history.loadState.refresh) {
        is LoadState.Loading -> if (history.itemCount == 0) {
            items(count = SKELETON_ROWS, key = { "skeleton-$it" }) { SkeletonCard(SkeletonRowLines) }
            return
        }
        is LoadState.Error -> {
            item(key = "refresh-error") { LoadError(onRetry = history::retry) }
            return
        }
        is LoadState.NotLoading -> if (refresh.endOfPaginationReached && history.itemCount == 0) {
            item(key = "empty") { Empty() }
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
private fun BalanceCard(state: AccountHistoryUiState) {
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
        Text(state.iban, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
    }
}

@Composable
private fun Filters(selected: HistoryFilter, onSelect: (HistoryFilter) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
        HistoryFilter.entries.forEach { filter ->
            FilterChip(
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
}

/** Money in is green with a plus, money out keeps the text color with a minus: never color alone (ADR-010). */
@Composable
private fun TransactionRow(item: HistoryItem.Transaction, onIntent: (AccountHistoryIntent) -> Unit) {
    val subtitle = transactionSubtitle(item)
    val paymentId = item.paymentId
    PlazaListRow(
        title = item.title,
        subtitle = subtitle,
        contentDescription = "${item.title}, $subtitle, ${item.amount}",
        onClick = paymentId?.let { { onIntent(AccountHistoryIntent.PaymentClicked(it)) } },
        onClickLabel = paymentId?.let { stringResource(Res.string.history_open_payment) },
    ) {
        AmountText(
            formattedAmount = item.amount,
            direction = if (item.isIncoming) AmountDirection.Positive else AmountDirection.Neutral,
            accessibilityLabel = item.amount,
        )
    }
}

@Composable
private fun LoadError(onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(PlazaSpacing.md), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(Res.string.history_error), style = PlazaTheme.typography.body)
        TextButton(onClick = onRetry) { Text(stringResource(Res.string.history_retry)) }
    }
}

@Composable
private fun Empty() {
    Column(Modifier.fillMaxWidth().padding(vertical = PlazaSpacing.lg)) {
        Text(stringResource(Res.string.history_empty_title), style = PlazaTheme.typography.title)
        Text(
            stringResource(Res.string.history_empty_body),
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textSecondary,
        )
    }
}

private const val SKELETON_ROWS = 6
private val FabHeightWithMargin = 80.dp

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
                    paymentStatus = PaymentStatusUi.Pending,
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
                    accountName = "Everyday",
                    iban = "UA90 3052 9929 9000 4149 1234 5678 9",
                    balance = "₴ 48 210,50",
                ),
            )
            Filters(HistoryFilter.MoneyOut) {}
        }
    }
}
