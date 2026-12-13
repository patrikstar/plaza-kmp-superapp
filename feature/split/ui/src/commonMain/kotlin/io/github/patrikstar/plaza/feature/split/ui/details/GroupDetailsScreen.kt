package io.github.patrikstar.plaza.feature.split.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountSize
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.split.presentation.details.ExpenseItem
import io.github.patrikstar.plaza.feature.split.presentation.details.GroupDetailsIntent
import io.github.patrikstar.plaza.feature.split.presentation.details.GroupDetailsUiState
import io.github.patrikstar.plaza.feature.split.presentation.details.GroupDetailsViewModel
import io.github.patrikstar.plaza.feature.split.presentation.details.MemberItem
import io.github.patrikstar.plaza.feature.split.presentation.details.PayerUi
import io.github.patrikstar.plaza.feature.split.presentation.groups.BalanceUi
import io.github.patrikstar.plaza.feature.split.ui.groups.SkeletonBar
import io.github.patrikstar.plaza.feature.split.ui.groups.withoutSign
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_back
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
import io.github.patrikstar.plaza.feature.split.ui.resources.ic_arrow_back
import org.jetbrains.compose.resources.painterResource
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
    GroupDetailsScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
}

/** Stateless rendering: state in, intents out. Previews and UI tests use this directly. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GroupDetailsScreen(
    state: GroupDetailsUiState,
    onIntent: (GroupDetailsIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val canvas = PlazaTheme.colors.bgCanvas

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = canvas,
        topBar = {
            LargeTopAppBar(
                title = { Text(state.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = { onIntent(GroupDetailsIntent.BackClicked) }) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_arrow_back),
                            contentDescription = stringResource(Res.string.group_details_back),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = canvas, scrolledContainerColor = canvas),
            )
        },
    ) { innerPadding ->
        val contentPadding = PaddingValues(
            start = PlazaSpacing.md,
            top = innerPadding.calculateTopPadding() + PlazaSpacing.xs,
            end = PlazaSpacing.md,
            bottom = innerPadding.calculateBottomPadding() + PlazaSpacing.md,
        )
        when {
            state.isLoading -> DetailsSkeleton(contentPadding)
            state.isNotFound -> NotFound(contentPadding)
            else -> DetailsContent(state, contentPadding)
        }
    }
}

@Composable
private fun DetailsContent(state: GroupDetailsUiState, contentPadding: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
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

private fun LazyListScope.sectionHeader(key: String, text: @Composable () -> String) {
    item(key = key) {
        Text(
            text = text(),
            style = PlazaTheme.typography.label,
            color = PlazaTheme.colors.textSecondary,
            modifier = Modifier
                .padding(top = PlazaSpacing.md, start = PlazaSpacing.xxs)
                .semantics { heading() },
        )
    }
}

/** The answer to "where do I stand in this group?" — the biggest thing on screen. */
@Composable
private fun BalanceCard(balance: BalanceUi) {
    PlazaCard(modifier = Modifier.fillMaxWidth()) {
        when (balance) {
            is BalanceUi.YouAreOwed -> HeroAmount(
                label = stringResource(Res.string.groups_you_are_owed),
                amount = balance.amount,
                direction = AmountDirection.Positive,
            )
            is BalanceUi.YouOwe -> HeroAmount(
                label = stringResource(Res.string.groups_you_owe),
                amount = balance.amount,
                direction = AmountDirection.Negative,
            )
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
    Text(
        text = label,
        style = PlazaTheme.typography.caption,
        color = PlazaTheme.colors.textSecondary,
        modifier = Modifier.clearAndSetSemantics { },
    )
    AmountText(
        formattedAmount = amount,
        direction = direction,
        accessibilityLabel = "$label ${amount.withoutSign()}",
        size = AmountSize.Hero,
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
                Avatar(name)
                Spacer(Modifier.width(PlazaSpacing.sm))
                Text(name, style = PlazaTheme.typography.body)
            }
        }
    }
}

/** Initial in a circle. Decorative: the name next to it is what screen readers read. */
@Composable
private fun Avatar(name: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(PlazaTheme.colors.surfaceRaised)
            .clearAndSetSemantics { },
    ) {
        Text(name.take(1).uppercase(), style = PlazaTheme.typography.label)
    }
}

@Composable
private fun ExpenseRow(expense: ExpenseItem) {
    val paidBy = when (val payer = expense.paidBy) {
        PayerUi.You -> stringResource(Res.string.group_details_paid_by_you)
        is PayerUi.Member -> stringResource(Res.string.group_details_paid_by, payer.name)
    }
    PlazaCard(
        // One TalkBack element: "Hotel, 2 nights, Paid by you, ₴ 1 600,00".
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = "${expense.title}, $paidBy, ${expense.amount}" },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = expense.title,
                    style = PlazaTheme.typography.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(text = paidBy, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
            }
            Spacer(Modifier.width(PlazaSpacing.sm))
            AmountText(
                formattedAmount = expense.amount,
                direction = AmountDirection.Neutral,
                accessibilityLabel = expense.amount,
            )
        }
    }
}

@Composable
private fun DetailsSkeleton(contentPadding: PaddingValues) {
    val loading = stringResource(Res.string.group_details_loading)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .clearAndSetSemantics { contentDescription = loading },
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        PlazaCard(modifier = Modifier.fillMaxWidth()) {
            SkeletonBar(width = 80.dp, height = 12.dp)
            SkeletonBar(width = 180.dp, height = 36.dp)
        }
        repeat(3) {
            PlazaCard(modifier = Modifier.fillMaxWidth()) {
                SkeletonBar(width = 160.dp, height = 20.dp)
                SkeletonBar(width = 80.dp, height = 12.dp)
            }
        }
    }
}

@Composable
private fun NotFound(contentPadding: PaddingValues) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = PlazaSpacing.lg),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(Res.string.group_details_not_found_title),
            style = PlazaTheme.typography.headline,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(PlazaSpacing.xs))
        Text(
            text = stringResource(Res.string.group_details_not_found_body),
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
        )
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
