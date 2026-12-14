package io.github.patrikstar.plaza.feature.split.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountSize
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.InitialAvatar
import io.github.patrikstar.plaza.core.designsystem.component.LabeledAmount
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.component.sectionHeader
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.split.presentation.details.ExpenseItem
import io.github.patrikstar.plaza.feature.split.presentation.details.GroupDetailsIntent
import io.github.patrikstar.plaza.feature.split.presentation.details.GroupDetailsUiState
import io.github.patrikstar.plaza.feature.split.presentation.details.GroupDetailsViewModel
import io.github.patrikstar.plaza.feature.split.presentation.details.MemberItem
import io.github.patrikstar.plaza.feature.split.presentation.details.PayerUi
import io.github.patrikstar.plaza.feature.split.presentation.groups.BalanceUi
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_add_expense
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_expenses
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_loading
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_members
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_no_expenses
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_not_found_body
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_not_found_title
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_paid_by
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_paid_by_you
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_you
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_settled
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_you_are_owed
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_you_owe
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Stateful entry. The ViewModel is scoped to this back stack entry (see `PlazaApp`), so opening two different groups
 * gives two ViewModels, each created with its own [groupId] via `parametersOf` (`@InjectedParam` in the ViewModel).
 */
@Composable
public fun GroupDetailsRoute(
    groupId: String,
    modifier: Modifier = Modifier,
    viewModel: GroupDetailsViewModel = koinViewModel { parametersOf(groupId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    GroupDetailsScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed)
}

/** Stateless rendering: state in, intents out. Previews and UI tests use this directly. */
@Composable
internal fun GroupDetailsScreen(
    state: GroupDetailsUiState,
    onIntent: (GroupDetailsIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = state.name,
        modifier = modifier,
        onBack = { onIntent(GroupDetailsIntent.BackClicked) },
        floatingActionButton = {
            // Only for a group that exists and is shown.
            if (!state.isLoading && !state.isNotFound) {
                PlazaButton(
                    text = stringResource(Res.string.group_details_add_expense),
                    onClick = { onIntent(GroupDetailsIntent.AddExpenseClicked) },
                )
            }
        },
    ) { contentPadding ->
        when {
            state.isLoading -> LoadingPlaceholder(stringResource(Res.string.group_details_loading), contentPadding) {
                SkeletonCard(listOf(DpSize(80.dp, 12.dp), DpSize(180.dp, 36.dp)))
                repeat(3) { SkeletonCard(SkeletonRowLines) }
            }
            state.isNotFound -> StateMessage(
                title = stringResource(Res.string.group_details_not_found_title),
                body = stringResource(Res.string.group_details_not_found_body),
                contentPadding = contentPadding,
            )
            else -> DetailsContent(state, contentPadding)
        }
    }
}

@Composable
private fun DetailsContent(state: GroupDetailsUiState, contentPadding: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // Extra bottom space so the last expense can scroll above the floating "Add expense" button.
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(LayoutDirection.Ltr),
            top = contentPadding.calculateTopPadding(),
            end = contentPadding.calculateEndPadding(LayoutDirection.Ltr),
            bottom = contentPadding.calculateBottomPadding() + FabSpace,
        ),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        item(key = "balance") { BalanceCard(state.balance) }

        sectionHeader(key = "members-header") { stringResource(Res.string.group_details_members) }
        item(key = "members") { MembersCard(state.members) }

        sectionHeader(key = "expenses-header") { stringResource(Res.string.group_details_expenses) }
        if (state.hasNoExpenses) {
            item(key = "no-expenses") {
                Text(
                    text = stringResource(Res.string.group_details_no_expenses),
                    style = PlazaTheme.typography.body,
                    color = PlazaTheme.colors.textSecondary,
                    modifier = Modifier.padding(vertical = PlazaSpacing.sm),
                )
            }
        } else {
            items(state.expenses, key = { it.id }) { expense -> ExpenseRow(expense) }
        }
    }
}

/** Height of the floating button plus its margin. */
private val FabSpace = 80.dp

/** The answer to "where do I stand in this group?" — the biggest thing on screen. */
@Composable
private fun BalanceCard(balance: BalanceUi) {
    PlazaCard(modifier = Modifier.fillMaxWidth()) {
        when (balance) {
            is BalanceUi.YouAreOwed -> HeroAmount(stringResource(Res.string.groups_you_are_owed), balance.amount, AmountDirection.Positive)
            is BalanceUi.YouOwe -> HeroAmount(stringResource(Res.string.groups_you_owe), balance.amount, AmountDirection.Negative)
            BalanceUi.Settled -> Text(
                text = stringResource(Res.string.groups_settled),
                style = PlazaTheme.typography.headline,
                modifier = Modifier.padding(vertical = PlazaSpacing.xs),
            )
        }
    }
}

@Composable
private fun HeroAmount(label: String, amount: String, direction: AmountDirection) {
    LabeledAmount(
        label = label,
        formattedAmount = amount,
        direction = direction,
        size = AmountSize.Hero,
        horizontalAlignment = Alignment.Start,
    )
}

@Composable
private fun MembersCard(members: List<MemberItem>) {
    val you = stringResource(Res.string.group_details_you)
    PlazaCard(modifier = Modifier.fillMaxWidth()) {
        members.forEachIndexed { index, member ->
            if (index > 0) HorizontalDivider(color = PlazaTheme.colors.borderSubtle)
            val name = if (member.isMe) you else member.name
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = PlazaSpacing.xs),
            ) {
                InitialAvatar(name)
                Spacer(Modifier.width(PlazaSpacing.sm))
                Text(name, style = PlazaTheme.typography.body)
            }
        }
    }
}

@Composable
private fun ExpenseRow(expense: ExpenseItem) {
    val paidBy = when (val payer = expense.paidBy) {
        PayerUi.You -> stringResource(Res.string.group_details_paid_by_you)
        is PayerUi.Member -> stringResource(Res.string.group_details_paid_by, payer.name)
    }
    PlazaListRow(
        title = expense.title,
        subtitle = paidBy,
        // One TalkBack element: "Hotel, 2 nights, Paid by you, ₴ 1 600,00".
        contentDescription = "${expense.title}, $paidBy, ${expense.amount}",
    ) {
        AmountText(formattedAmount = expense.amount, direction = AmountDirection.Neutral, accessibilityLabel = expense.amount)
    }
}

// --- Previews (stateless screen with hand-made state; no Koin, no ViewModel) ---

private val previewState = GroupDetailsUiState(
    isLoading = false,
    name = "Weekend in Lviv",
    balance = BalanceUi.YouAreOwed("+₴ 230,00"),
    members = listOf(
        MemberItem("me", "Dmytro", isMe = true),
        MemberItem("andrii", "Andrii", isMe = false),
        MemberItem("olena", "Olena", isMe = false),
        MemberItem("taras", "Taras", isMe = false),
    ),
    expenses = listOf(
        ExpenseItem("3", "Museum tickets", "₴ 1 200,00", PayerUi.Member("Taras")),
        ExpenseItem("2", "Dinner at the market square", "₴ 2 680,00", PayerUi.Member("Olena")),
        ExpenseItem("1", "Hotel, 2 nights", "₴ 1 600,00", PayerUi.You),
    ),
)

@Composable
private fun PreviewScreen(state: GroupDetailsUiState, dark: Boolean) {
    PlazaTheme(darkTheme = dark) {
        GroupDetailsScreen(state = state, onIntent = {})
    }
}

@Preview
@Composable
private fun GroupDetailsDarkPreview() {
    PreviewScreen(previewState, dark = true)
}

@Preview
@Composable
private fun GroupDetailsLightPreview() {
    PreviewScreen(previewState, dark = false)
}

@Preview
@Composable
private fun GroupDetailsNoExpensesPreview() {
    PreviewScreen(previewState.copy(balance = BalanceUi.Settled, expenses = emptyList()), dark = true)
}

@Preview
@Composable
private fun GroupDetailsLoadingPreview() {
    PreviewScreen(GroupDetailsUiState(isLoading = true), dark = false)
}

@Preview
@Composable
private fun GroupDetailsNotFoundPreview() {
    PreviewScreen(GroupDetailsUiState(isLoading = false, isNotFound = true), dark = true)
}
