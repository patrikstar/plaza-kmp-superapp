package io.github.patrikstar.plaza.feature.accounts.ui.closed

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaGroupedRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaRowGroup
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.feature.accounts.presentation.closed.ClosedAccountUi
import io.github.patrikstar.plaza.feature.accounts.presentation.closed.ClosedAccountsIntent
import io.github.patrikstar.plaza.feature.accounts.presentation.closed.ClosedAccountsUiState
import io.github.patrikstar.plaza.feature.accounts.presentation.closed.ClosedAccountsViewModel
import io.github.patrikstar.plaza.feature.accounts.presentation.history.HistoryItem
import io.github.patrikstar.plaza.feature.accounts.ui.dayHeaderText
import io.github.patrikstar.plaza.feature.accounts.ui.resources.Res
import io.github.patrikstar.plaza.feature.accounts.ui.resources.account_closed_on
import io.github.patrikstar.plaza.feature.accounts.ui.resources.closed_accounts_empty_body
import io.github.patrikstar.plaza.feature.accounts.ui.resources.closed_accounts_empty_title
import io.github.patrikstar.plaza.feature.accounts.ui.resources.closed_accounts_title
import io.github.patrikstar.plaza.feature.accounts.ui.resources.history_row_subtitle
import io.github.patrikstar.plaza.feature.accounts.ui.resources.ic_accounts
import io.github.patrikstar.plaza.feature.accounts.ui.resources.overview_loading
import io.github.patrikstar.plaza.feature.accounts.ui.resources.overview_open_history
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun ClosedAccountsRoute(modifier: Modifier = Modifier, viewModel: ClosedAccountsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()
    ClosedAccountsScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun ClosedAccountsScreen(
    state: ClosedAccountsUiState,
    onIntent: (ClosedAccountsIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.closed_accounts_title),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(ClosedAccountsIntent.BackClicked) },
    ) { contentPadding ->
        when {
            state.isLoading -> LoadingPlaceholder(stringResource(Res.string.overview_loading), contentPadding) {
                repeat(2) { SkeletonCard(SkeletonRowLines) }
            }
            state.accounts.isEmpty() -> StateMessage(
                title = stringResource(Res.string.closed_accounts_empty_title),
                body = stringResource(Res.string.closed_accounts_empty_body),
                contentPadding = contentPadding,
                icon = painterResource(Res.drawable.ic_accounts),
            )
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
                item {
                    PlazaRowGroup(state.accounts) { account ->
                        AccountRow(account, onClick = { onIntent(ClosedAccountsIntent.AccountClicked(account.id)) })
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountRow(account: ClosedAccountUi, onClick: () -> Unit) {
    val closed = stringResource(Res.string.account_closed_on, dayHeaderText(account.closedOn))
    val subtitle = stringResource(Res.string.history_row_subtitle, account.iban, closed)
    PlazaGroupedRow(
        title = account.name,
        subtitle = subtitle,
        onClick = onClick,
        onClickLabel = stringResource(Res.string.overview_open_history),
        contentDescription = "${account.name}, ${account.currencyCode}, $subtitle",
    ) {
        Text(account.currencyCode, style = PlazaTheme.typography.label, color = PlazaTheme.colors.textSecondary)
    }
}

private val previewState = ClosedAccountsUiState(
    isLoading = false,
    accounts = listOf(
        ClosedAccountUi(
            id = "a",
            name = "Currency account",
            iban = "UA37 … 4567",
            currencyCode = "EUR",
            closedOn = HistoryItem.DayHeader(2026, 12, 23, isToday = true, isYesterday = false),
        ),
        ClosedAccountUi(
            id = "b",
            name = "Travel",
            iban = "UA90 … 6789",
            currencyCode = "USD",
            closedOn = HistoryItem.DayHeader(2026, 11, 2, isToday = false, isYesterday = false),
        ),
    ),
)

@Preview
@Composable
private fun ClosedAccountsDarkPreview() {
    PlazaTheme(darkTheme = true) { ClosedAccountsScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun ClosedAccountsLoadingPreview() {
    PlazaTheme(darkTheme = false) { ClosedAccountsScreen(ClosedAccountsUiState(), onIntent = {}) }
}
