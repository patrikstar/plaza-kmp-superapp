package io.github.patrikstar.plaza.feature.subscriptions.ui.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountSize
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.LabeledAmount
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCaption
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.component.fillScrollable
import io.github.patrikstar.plaza.core.designsystem.component.pullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.sectionHeader
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.subscriptions.presentation.BillingPeriodUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.PaymentDayUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.ProblemReasonUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.ProblemUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.ServiceMarkUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.SubscriptionItem
import io.github.patrikstar.plaza.feature.subscriptions.presentation.list.SubscriptionListIntent
import io.github.patrikstar.plaza.feature.subscriptions.presentation.list.SubscriptionListUiState
import io.github.patrikstar.plaza.feature.subscriptions.presentation.list.SubscriptionListViewModel
import io.github.patrikstar.plaza.feature.subscriptions.presentation.list.TotalsUi
import io.github.patrikstar.plaza.feature.subscriptions.ui.ServiceMark
import io.github.patrikstar.plaza.feature.subscriptions.ui.dayText
import io.github.patrikstar.plaza.feature.subscriptions.ui.periodText
import io.github.patrikstar.plaza.feature.subscriptions.ui.problemText
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.Res
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.by_card
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.ic_subscriptions
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.subscription_description
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.subscription_open
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.subscriptions_add
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.subscriptions_all
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.subscriptions_empty_body
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.subscriptions_empty_title
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.subscriptions_later
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.subscriptions_loading
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.subscriptions_note
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.subscriptions_soon
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.subscriptions_title
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.totals_about
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.totals_converted
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.totals_counting
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.totals_month
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.totals_year
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun SubscriptionListRoute(
    modifier: Modifier = Modifier,
    viewModel: SubscriptionListViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    SubscriptionListScreen(
        state = state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        refresh = viewModel.pullToRefresh(overlays, isEnabled = !state.isLoading),
    )
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun SubscriptionListScreen(
    state: SubscriptionListUiState,
    onIntent: (SubscriptionListIntent) -> Unit,
    modifier: Modifier = Modifier,
    refresh: PullToRefresh? = null,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.subscriptions_title),
        modifier = modifier,
        refresh = refresh,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(SubscriptionListIntent.BackClicked) },
        actionBar = if (state.isLoading) {
            null
        } else {
            {
                PlazaButton(
                    text = stringResource(Res.string.subscriptions_add),
                    onClick = { onIntent(SubscriptionListIntent.AddClicked) },
                    modifier = Modifier.weight(1f),
                )
            }
        },
    ) { contentPadding ->
        when {
            state.isLoading -> LoadingPlaceholder(stringResource(Res.string.subscriptions_loading), contentPadding) {
                repeat(5) { SkeletonCard(SkeletonRowLines) }
            }
            state.isEmpty -> StateMessage(
                title = stringResource(Res.string.subscriptions_empty_title),
                body = stringResource(Res.string.subscriptions_empty_body),
                contentPadding = contentPadding,
                modifier = Modifier.fillScrollable(),
                icon = painterResource(Res.drawable.ic_subscriptions),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                item(key = "totals") { TotalsCard(state.totals) }
                if (state.soon.isNotEmpty()) {
                    sectionHeader(key = "soon") { stringResource(Res.string.subscriptions_soon) }
                    rows(state.soon, onIntent)
                }
                if (state.later.isNotEmpty()) {
                    sectionHeader(key = "later") {
                        val isAll = state.soon.isEmpty()
                        stringResource(if (isAll) Res.string.subscriptions_all else Res.string.subscriptions_later)
                    }
                    rows(state.later, onIntent)
                }
                item(key = "note") { Note(stringResource(Res.string.subscriptions_note)) }
            }
        }
    }
}

private fun LazyListScope.rows(items: List<SubscriptionItem>, onIntent: (SubscriptionListIntent) -> Unit) {
    items(items, key = { it.id }) { item ->
        val period = periodText(item.period)
        val day = item.problem?.let { problemText(it) } ?: dayText(item.next)
        val method = if (item.isPaidByCard) stringResource(Res.string.by_card) else null
        PlazaListRow(
            title = item.name,
            subtitle = listOfNotNull(day, period, method).joinToString(" · "),
            onClick = { onIntent(SubscriptionListIntent.SubscriptionClicked(item.id)) },
            onClickLabel = stringResource(Res.string.subscription_open),
            contentDescription = listOfNotNull(
                stringResource(Res.string.subscription_description, item.name, item.amount, period, dayText(item.next)),
                method,
                item.problem?.let { problemText(it) },
            ).joinToString(", "),
            leading = { ServiceMark(item.name, item.mark) },
            trailing = { AmountText(item.amount, AmountDirection.Neutral, accessibilityLabel = item.amount) },
        )
    }
}

@Composable
private fun TotalsCard(totals: TotalsUi?) {
    PlazaCard(Modifier.fillMaxWidth()) {
        val monthly = totals?.monthly?.map { about(it, totals.isConverted) }
        LabeledAmount(
            label = stringResource(Res.string.totals_month),
            formattedAmount = monthly?.joinToString(" + ") ?: stringResource(Res.string.totals_counting),
            direction = AmountDirection.Neutral,
            // Several currencies wouldn't fit in the large type.
            size = if (monthly?.size == 1) AmountSize.Hero else AmountSize.Row,
            horizontalAlignment = Alignment.Start,
        )
        if (totals != null) {
            val yearly = totals.yearly.map { about(it, totals.isConverted) }.joinToString(" + ")
            Text(
                text = stringResource(Res.string.totals_year, yearly),
                style = PlazaTheme.typography.body,
                color = PlazaTheme.colors.textSecondary,
            )
            if (totals.isConverted) PlazaCaption(stringResource(Res.string.totals_converted))
        }
    }
}

@Composable
private fun about(amount: String, isConverted: Boolean): String =
    if (isConverted) stringResource(Res.string.totals_about, amount) else amount

@Composable
private fun Note(text: String) {
    PlazaCaption(text, Modifier.padding(top = PlazaSpacing.md, start = PlazaSpacing.xxs))
}

@Preview
@Composable
private fun SubscriptionListPreview() {
    PlazaTheme(darkTheme = true) {
        SubscriptionListScreen(
            state = SubscriptionListUiState(
                isLoading = false,
                totals = TotalsUi(listOf("₴ 1 214,50"), listOf("₴ 14 574,00"), isConverted = true),
                soon = previewItems.take(2),
                later = previewItems.drop(2),
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun SubscriptionListWithoutRatesPreview() {
    PlazaTheme(darkTheme = false) {
        SubscriptionListScreen(
            state = SubscriptionListUiState(
                isLoading = false,
                totals = TotalsUi(listOf("€ 9,99", "₴ 750,00"), listOf("€ 119,88", "₴ 9 000,00"), isConverted = false),
                later = previewItems,
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun SubscriptionListEmptyPreview() {
    PlazaTheme(darkTheme = true) {
        SubscriptionListScreen(SubscriptionListUiState(isLoading = false), onIntent = {})
    }
}

private val previewItems = listOf(
    SubscriptionItem(
        id = "1",
        name = "Netflix",
        amount = "€ 9,99",
        period = BillingPeriodUi.Month,
        next = PaymentDayUi(daysLeft = 0, day = 26, month = 12, year = 2026, isThisYear = true),
        mark = ServiceMarkUi("netflix", 0xE50914),
    ),
    SubscriptionItem(
        id = "2",
        name = "Gym",
        amount = "₴ 750,00",
        period = BillingPeriodUi.Month,
        isPaidByCard = true,
        problem = ProblemUi(ProblemReasonUi.NotEnoughMoney, isRetried = true),
        next = PaymentDayUi(daysLeft = 4, day = 30, month = 12, year = 2026, isThisYear = true),
        mark = null,
    ),
    SubscriptionItem(
        id = "3",
        name = "iCloud+",
        amount = "\$ 0,99",
        period = BillingPeriodUi.Year,
        next = PaymentDayUi(daysLeft = 40, day = 4, month = 2, year = 2027, isThisYear = false),
        mark = ServiceMarkUi("icloud-plus", 0x3693F3),
    ),
)
