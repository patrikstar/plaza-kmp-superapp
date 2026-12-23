package io.github.patrikstar.plaza.feature.budget.ui.month

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SectionMessage
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.TintTile
import io.github.patrikstar.plaza.core.designsystem.component.sectionHeader
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.budget.presentation.CategoryLabel
import io.github.patrikstar.plaza.feature.budget.presentation.month.CategoryRow
import io.github.patrikstar.plaza.feature.budget.presentation.month.DonutSlice
import io.github.patrikstar.plaza.feature.budget.presentation.month.ExpenseRow
import io.github.patrikstar.plaza.feature.budget.presentation.month.MonthIntent
import io.github.patrikstar.plaza.feature.budget.presentation.month.MonthUiState
import io.github.patrikstar.plaza.feature.budget.presentation.month.MonthViewModel
import io.github.patrikstar.plaza.feature.budget.ui.categoryColor
import io.github.patrikstar.plaza.feature.budget.ui.chart.DonutChart
import io.github.patrikstar.plaza.feature.budget.ui.chart.DonutSegment
import io.github.patrikstar.plaza.feature.budget.ui.displayName
import io.github.patrikstar.plaza.feature.budget.ui.monthTitle
import io.github.patrikstar.plaza.feature.budget.ui.resources.Res
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_add_expense
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_categories
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_categories_action
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_chart_a11y
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_chart_empty
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_chart_limit_a11y
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_expense_edit
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_expense_subtitle
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_expenses
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_from_bank
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_from_split
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_import_action
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_import_bank_action
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_left
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_loading
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_next
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_no_expenses
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_no_expenses_body
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_of_limit
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_over
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_previous
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_screen_title
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_spent
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_spent_of_limit
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun MonthRoute(
    modifier: Modifier = Modifier,
    viewModel: MonthViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    MonthScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun MonthScreen(
    state: MonthUiState,
    onIntent: (MonthIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.month_screen_title),
        modifier = modifier,
        onBack = { onIntent(MonthIntent.BackClicked) },
        actionBar = if (!state.isLoading) {
            {
                PlazaButton(
                    text = stringResource(Res.string.month_add_expense),
                    onClick = { onIntent(MonthIntent.AddExpenseClicked) },
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            null
        },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.month_loading), contentPadding) {
                SkeletonCard(SkeletonRowLines, Modifier.height(240.dp))
                repeat(3) { SkeletonCard(SkeletonRowLines) }
            }
        } else {
            MonthContent(state, onIntent, contentPadding)
        }
    }
}

@Composable
private fun MonthContent(state: MonthUiState, onIntent: (MonthIntent) -> Unit, contentPadding: PaddingValues) {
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
        item(key = "switcher") { MonthSwitcher(state, onIntent) }
        item(key = "chart") { SpendingCard(state) }
        item(key = "actions") { Actions(onIntent) }

        if (state.categories.isNotEmpty()) {
            sectionHeader(key = "categories-header") { stringResource(Res.string.month_categories) }
            items(state.categories, key = { "category-${it.id}" }) { CategoryRowItem(it) }
        }

        sectionHeader(key = "expenses-header") { stringResource(Res.string.month_expenses) }
        if (state.hasNoExpenses) {
            item(key = "no-expenses") {
                SectionMessage(
                    title = stringResource(Res.string.month_no_expenses),
                    body = stringResource(Res.string.month_no_expenses_body),
                )
            }
        } else {
            items(state.expenses, key = { "expense-${it.id}" }) { expense ->
                ExpenseRowItem(expense, onClick = { onIntent(MonthIntent.ExpenseClicked(expense.id)) })
            }
        }
    }
}

/** Arrows as text glyphs: the design system has no icon set, and these read clearly at title size. */
@Composable
private fun MonthSwitcher(state: MonthUiState, onIntent: (MonthIntent) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        val previous = stringResource(Res.string.month_previous)
        IconButton(
            onClick = { onIntent(MonthIntent.PreviousMonthClicked) },
            modifier = Modifier.semantics { contentDescription = previous },
        ) { Text("‹", style = PlazaTheme.typography.headline) }
        Text(
            text = monthTitle(state.year, state.month),
            style = PlazaTheme.typography.title,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        val next = stringResource(Res.string.month_next)
        IconButton(
            onClick = { onIntent(MonthIntent.NextMonthClicked) },
            enabled = state.canGoForward,
            modifier = Modifier.semantics { contentDescription = next },
        ) { Text("›", style = PlazaTheme.typography.headline) }
    }
}

@Composable
private fun SpendingCard(state: MonthUiState) {
    val segments = state.slices.map { DonutSegment(it.fraction, categoryColor(it.colorIndex)) }
    val description = state.totalLimit?.let { limit ->
        stringResource(Res.string.month_chart_limit_a11y, state.totalSpent, limit)
    } ?: stringResource(Res.string.month_chart_a11y, state.totalSpent, monthTitle(state.year, state.month))
    PlazaCard(modifier = Modifier.fillMaxWidth()) {
        DonutChart(
            segments = segments,
            contentDescription = description,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = PlazaSpacing.sm),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(
                        if (segments.isEmpty()) Res.string.month_chart_empty else Res.string.month_spent,
                    ),
                    style = PlazaTheme.typography.caption,
                    color = PlazaTheme.colors.textSecondary,
                )
                Text(
                    text = state.totalSpent,
                    style = PlazaTheme.typography.amountRow,
                    color = if (state.isOverTotalLimit) PlazaTheme.colors.amountNegative else Color.Unspecified,
                    textAlign = TextAlign.Center,
                )
                state.totalLimit?.let { limit ->
                    Text(
                        text = stringResource(Res.string.month_of_limit, limit),
                        style = PlazaTheme.typography.caption,
                        color = PlazaTheme.colors.textSecondary,
                    )
                }
            }
        }
    }
}

/** Categories, then the two imports side by side: three buttons in one row don't fit their labels. */
@Composable
private fun Actions(onIntent: (MonthIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs), modifier = Modifier.fillMaxWidth()) {
        PlazaButton(
            text = stringResource(Res.string.month_categories_action),
            onClick = { onIntent(MonthIntent.CategoriesClicked) },
            style = PlazaButtonStyle.Secondary,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs), modifier = Modifier.fillMaxWidth()) {
            PlazaButton(
                text = stringResource(Res.string.month_import_action),
                onClick = { onIntent(MonthIntent.ImportFromSplitClicked) },
                style = PlazaButtonStyle.Secondary,
                modifier = Modifier.weight(1f),
            )
            PlazaButton(
                text = stringResource(Res.string.month_import_bank_action),
                onClick = { onIntent(MonthIntent.ImportFromBankClicked) },
                style = PlazaButtonStyle.Secondary,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** One TalkBack element: "Groceries, ₴ 800,00 of ₴ 1 000,00, ₴ 200,00 left". */
@Composable
private fun CategoryRowItem(row: CategoryRow) {
    val name = row.label.displayName()
    val amounts = row.limit?.let { stringResource(Res.string.month_spent_of_limit, row.spent, it) } ?: row.spent
    val remaining = row.remaining?.let {
        stringResource(if (row.isOverLimit) Res.string.month_over else Res.string.month_left, it)
    }
    PlazaCard(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = listOfNotNull(name, amounts, remaining).joinToString(", ") },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ColorDot(row.label)
            Spacer(Modifier.width(PlazaSpacing.sm))
            Text(name, style = PlazaTheme.typography.body, modifier = Modifier.weight(1f))
            Text(amounts, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
        }
        row.progress?.let { progress ->
            Spacer(Modifier.height(PlazaSpacing.xs))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
                color = if (row.isOverLimit) PlazaTheme.colors.amountNegative else categoryColor(row.label.colorIndex),
                trackColor = PlazaTheme.colors.surfaceMuted,
                drawStopIndicator = {},
            )
        }
        remaining?.let {
            Spacer(Modifier.height(PlazaSpacing.xxs))
            Text(
                text = it,
                style = PlazaTheme.typography.caption,
                color = if (row.isOverLimit) PlazaTheme.colors.amountNegative else PlazaTheme.colors.textSecondary,
            )
        }
    }
}

@Composable
internal fun ColorDot(label: CategoryLabel, modifier: Modifier = Modifier) {
    Spacer(modifier.size(12.dp).background(categoryColor(label.colorIndex), CircleShape))
}

@Composable
private fun ExpenseRowItem(expense: ExpenseRow, onClick: () -> Unit) {
    val category = expense.category.displayName()
    val subtitle = buildList {
        add(stringResource(Res.string.month_expense_subtitle, category, expense.day))
        if (expense.isFromSplit) add(stringResource(Res.string.month_from_split))
        if (expense.isFromBank) add(stringResource(Res.string.month_from_bank))
    }.joinToString(" · ")
    PlazaListRow(
        title = expense.title,
        subtitle = subtitle,
        onClick = onClick,
        onClickLabel = stringResource(Res.string.month_expense_edit),
        contentDescription = "${expense.title}, $subtitle, ${expense.amount}",
        leading = { TintTile(expense.title) },
    ) {
        AmountText(
            formattedAmount = expense.amount,
            direction = AmountDirection.Neutral,
            accessibilityLabel = expense.amount,
        )
    }
}

private val groceries = CategoryLabel(presetKey = "groceries", name = "Groceries", colorIndex = 0)
private val dining = CategoryLabel(presetKey = "dining", name = "Dining out", colorIndex = 1)
private val pets = CategoryLabel(presetKey = null, name = "Pets", colorIndex = 2)

private val previewState = MonthUiState(
    isLoading = false,
    year = 2026,
    month = 12,
    totalSpent = "₴ 9 650,00",
    totalLimit = "₴ 12 000,00",
    slices = listOf(DonutSlice(0, 0.55f), DonutSlice(1, 0.3f), DonutSlice(2, 0.15f)),
    categories = listOf(
        CategoryRow(1, groceries, "₴ 5 300,00", "₴ 6 000,00", "₴ 700,00", 0.88f, isOverLimit = false),
        CategoryRow(2, dining, "₴ 2 900,00", "₴ 2 000,00", "₴ 900,00", 1f, isOverLimit = true),
        CategoryRow(3, pets, "₴ 1 450,00", null, null, null, isOverLimit = false),
    ),
    expenses = listOf(
        ExpenseRow(1, "Silpo", "₴ 1 240,00", groceries, day = 18, isFromSplit = false),
        ExpenseRow(2, "Dinner in Lviv", "₴ 900,00", dining, day = 14, isFromSplit = true),
        ExpenseRow(3, "Vet", "₴ 1 450,00", pets, day = 3, isFromSplit = false),
    ),
)

@Preview
@Composable
private fun MonthDarkPreview() {
    PlazaTheme(darkTheme = true) { MonthScreen(state = previewState, onIntent = {}) }
}

@Preview
@Composable
private fun MonthLightPreview() {
    PlazaTheme(darkTheme = false) { MonthScreen(state = previewState, onIntent = {}) }
}

@Preview
@Composable
private fun MonthEmptyPreview() {
    PlazaTheme(darkTheme = true) {
        MonthScreen(
            state = MonthUiState(
                isLoading = false,
                year = 2026,
                month = 11,
                totalSpent = "₴ 0,00",
            ),
            onIntent = {
            },
        )
    }
}

@Preview
@Composable
private fun MonthLoadingPreview() {
    PlazaTheme(darkTheme = true) { MonthScreen(state = MonthUiState(), onIntent = {}) }
}
