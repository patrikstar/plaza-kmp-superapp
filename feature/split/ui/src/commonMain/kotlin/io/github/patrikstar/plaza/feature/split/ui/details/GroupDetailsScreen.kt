package io.github.patrikstar.plaza.feature.split.ui.details

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SectionMessage
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.TintTile
import io.github.patrikstar.plaza.core.designsystem.component.sectionHeader
import io.github.patrikstar.plaza.core.designsystem.overlay.ChoiceDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.DialogChoice
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.split.presentation.details.ExpenseItem
import io.github.patrikstar.plaza.feature.split.presentation.details.GroupDetailsDialog
import io.github.patrikstar.plaza.feature.split.presentation.details.GroupDetailsIntent
import io.github.patrikstar.plaza.feature.split.presentation.details.GroupDetailsUiState
import io.github.patrikstar.plaza.feature.split.presentation.details.GroupDetailsViewModel
import io.github.patrikstar.plaza.feature.split.presentation.details.MemberItem
import io.github.patrikstar.plaza.feature.split.presentation.details.PersonUi
import io.github.patrikstar.plaza.feature.split.presentation.details.RemovedMemberShares
import io.github.patrikstar.plaza.feature.split.presentation.details.SettlementItem
import io.github.patrikstar.plaza.feature.split.presentation.details.TransferItem
import io.github.patrikstar.plaza.feature.split.presentation.groups.BalanceUi
import io.github.patrikstar.plaza.feature.split.ui.LostChangesCard
import io.github.patrikstar.plaza.feature.split.ui.paymentText
import io.github.patrikstar.plaza.feature.split.ui.personName
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_add_expense
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_add_member
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_all_settled
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_edit_expense_action
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_expenses
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_loading
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_members
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_move_to_budget
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_no_expenses
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_no_expenses_body
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_paid_by
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_paid_by_you
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_payment
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_payment_to_you
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_payments
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_remove_member
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_remove_member_body
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_remove_member_keep
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_remove_member_redistribute
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_remove_member_title
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_settle_up_action
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_transfer
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_transfer_description
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_who_pays_whom
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_you
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_you_paid
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_settled
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_you_are_owed
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_you_owe
import io.github.patrikstar.plaza.feature.split.ui.withSendingState
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
public fun GroupDetailsRoute(
    groupId: String,
    modifier: Modifier = Modifier,
    viewModel: GroupDetailsViewModel = koinViewModel { parametersOf(groupId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    GroupDetailsScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            if (dialog is GroupDetailsDialog) GroupDetailsDialog(dialog, viewModel::onIntent, onDismiss)
        },
    )
}

@Composable
private fun GroupDetailsDialog(
    dialog: GroupDetailsDialog,
    onIntent: (GroupDetailsIntent) -> Unit,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        is GroupDetailsDialog.ConfirmRemoveMember -> {
            val remove = { shares: RemovedMemberShares ->
                onIntent(GroupDetailsIntent.RemoveMemberConfirmed(dialog.memberId, shares))
            }
            ChoiceDialog(
                title = stringResource(Res.string.group_details_remove_member_title, dialog.name),
                body = stringResource(Res.string.group_details_remove_member_body),
                choices = listOf(
                    DialogChoice(
                        text = stringResource(Res.string.group_details_remove_member_redistribute),
                        onClick = { remove(RemovedMemberShares.Redistribute) },
                    ),
                    DialogChoice(
                        text = stringResource(Res.string.group_details_remove_member_keep),
                        onClick = { remove(RemovedMemberShares.Keep) },
                    ),
                ),
                onDismiss = onDismiss,
            )
        }
    }
}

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
        actionBar = if (!state.isLoading) {
            {
                PlazaButton(
                    text = stringResource(Res.string.group_details_add_expense),
                    onClick = { onIntent(GroupDetailsIntent.AddExpenseClicked) },
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            null
        },
    ) { contentPadding ->
        when {
            state.isLoading -> LoadingPlaceholder(stringResource(Res.string.group_details_loading), contentPadding) {
                SkeletonCard(listOf(DpSize(80.dp, 12.dp), DpSize(180.dp, 36.dp)))
                repeat(3) { SkeletonCard(SkeletonRowLines) }
            }
            else -> DetailsContent(state, onIntent, contentPadding)
        }
    }
}

@Composable
private fun DetailsContent(
    state: GroupDetailsUiState,
    onIntent: (GroupDetailsIntent) -> Unit,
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
        if (state.hasLostChanges) {
            item(key = "lost-changes") {
                LostChangesCard(
                    groupName = state.name,
                    isGroupGone = false,
                    onSeen = { onIntent(GroupDetailsIntent.LostChangesSeen) },
                )
            }
        }
        item(key = "balance") { BalanceCard(state.balance) }

        sectionHeader(key = "transfers-header") { stringResource(Res.string.group_details_who_pays_whom) }
        item(key = "transfers") {
            TransfersCard(state.transfers) { onIntent(GroupDetailsIntent.TransferClicked(it.fromId, it.toId)) }
        }

        sectionHeader(key = "members-header") { stringResource(Res.string.group_details_members) }
        item(key = "members") { MembersCard(state.members, onIntent) }

        sectionHeader(key = "expenses-header") { stringResource(Res.string.group_details_expenses) }
        if (state.hasNoExpenses) {
            item(key = "no-expenses") {
                SectionMessage(
                    title = stringResource(Res.string.group_details_no_expenses),
                    body = stringResource(Res.string.group_details_no_expenses_body),
                )
            }
        } else {
            items(state.expenses, key = { it.id }) { expense ->
                ExpenseRow(expense, onClick = { onIntent(GroupDetailsIntent.ExpenseClicked(expense.id)) })
            }
        }
        if (state.canMoveToBudget) {
            item(key = "move-to-budget") {
                PlazaButton(
                    text = stringResource(Res.string.group_details_move_to_budget),
                    onClick = { onIntent(GroupDetailsIntent.MoveToBudgetClicked) },
                    style = PlazaButtonStyle.Secondary,
                    modifier = Modifier.fillMaxWidth().padding(top = PlazaSpacing.xs),
                )
            }
        }

        if (state.settlements.isNotEmpty()) {
            sectionHeader(key = "payments-header") { stringResource(Res.string.group_details_payments) }
            items(state.settlements, key = { it.id }) { SettlementRow(it) }
        }
    }
}

@Composable
private fun BalanceCard(balance: BalanceUi) {
    PlazaCard(modifier = Modifier.fillMaxWidth()) {
        when (balance) {
            is BalanceUi.YouAreOwed -> HeroAmount(
                stringResource(Res.string.groups_you_are_owed),
                balance.amount,
                AmountDirection.Positive,
            )
            is BalanceUi.YouOwe -> HeroAmount(
                stringResource(Res.string.groups_you_owe),
                balance.amount,
                AmountDirection.Negative,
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
    LabeledAmount(
        label = label,
        formattedAmount = amount,
        direction = direction,
        size = AmountSize.Hero,
        horizontalAlignment = Alignment.Start,
    )
}

@Composable
private fun MembersCard(members: List<MemberItem>, onIntent: (GroupDetailsIntent) -> Unit) {
    val you = stringResource(Res.string.group_details_you)
    PlazaCard(modifier = Modifier.fillMaxWidth()) {
        members.forEachIndexed { index, member ->
            if (index > 0) HorizontalDivider(color = PlazaTheme.colors.borderSubtle)
            val name = if (member.isMe) you else member.name
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                InitialAvatar(name)
                Spacer(Modifier.width(PlazaSpacing.sm))
                Text(name, style = PlazaTheme.typography.body, modifier = Modifier.weight(1f))
                MemberBalance(member.balance)
                if (member.canRemove) {
                    val removeLabel = stringResource(Res.string.group_details_remove_member, name)
                    TextButton(
                        onClick = { onIntent(GroupDetailsIntent.RemoveMemberClicked(member.id)) },
                        modifier = Modifier.semantics { contentDescription = removeLabel },
                    ) {
                        Text("✕", color = PlazaTheme.colors.textSecondary)
                    }
                }
            }
        }
        HorizontalDivider(color = PlazaTheme.colors.borderSubtle)
        TextButton(onClick = { onIntent(GroupDetailsIntent.AddMemberClicked) }) {
            Text(stringResource(Res.string.group_details_add_member), style = PlazaTheme.typography.label)
        }
    }
}

@Composable
private fun MemberBalance(balance: BalanceUi) {
    when (balance) {
        is BalanceUi.YouAreOwed -> AmountText(balance.amount, AmountDirection.Positive, balance.amount)
        is BalanceUi.YouOwe -> AmountText(balance.amount, AmountDirection.Negative, balance.amount)
        BalanceUi.Settled -> Unit
    }
}

@Composable
private fun TransfersCard(transfers: List<TransferItem>, onClick: (TransferItem) -> Unit) {
    PlazaCard(modifier = Modifier.fillMaxWidth()) {
        if (transfers.isEmpty()) {
            Text(
                text = stringResource(Res.string.group_details_all_settled),
                style = PlazaTheme.typography.body,
                color = PlazaTheme.colors.textSecondary,
                modifier = Modifier.padding(vertical = PlazaSpacing.sm),
            )
        }
        transfers.forEachIndexed { index, transfer ->
            if (index > 0) HorizontalDivider(color = PlazaTheme.colors.borderSubtle)
            TransferRow(transfer, onClick = { onClick(transfer) })
        }
    }
}

@Composable
private fun TransferRow(transfer: TransferItem, onClick: () -> Unit) {
    val from = personName(transfer.from)
    val to = personName(transfer.to)
    val description = stringResource(Res.string.group_details_transfer_description, from, to, transfer.amount)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClickLabel = stringResource(Res.string.group_details_settle_up_action), onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        Text(
            text = stringResource(Res.string.group_details_transfer, from, to),
            style = PlazaTheme.typography.body,
            modifier = Modifier.weight(1f),
        )
        AmountText(transfer.amount, AmountDirection.Neutral, transfer.amount)
        Spacer(Modifier.width(PlazaSpacing.xs))
        Text("›", style = PlazaTheme.typography.headline, color = PlazaTheme.colors.textSecondary)
    }
}

@Composable
private fun SettlementRow(settlement: SettlementItem) {
    val title = paymentText(
        settlement.from,
        settlement.to,
        betweenOthers = Res.string.group_details_payment,
        toYou = Res.string.group_details_payment_to_you,
        fromYou = Res.string.group_details_you_paid,
    ).let { withSendingState(it, settlement.isUnsent) }
    PlazaCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = "$title, ${settlement.amount}" },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 40.dp)) {
            Text(title, style = PlazaTheme.typography.body, modifier = Modifier.weight(1f))
            AmountText(settlement.amount, AmountDirection.Neutral, settlement.amount)
        }
    }
}

@Composable
private fun ExpenseRow(expense: ExpenseItem, onClick: () -> Unit) {
    val paidBy = when (val payer = expense.paidBy) {
        PersonUi.You -> stringResource(Res.string.group_details_paid_by_you)
        is PersonUi.Member -> stringResource(Res.string.group_details_paid_by, payer.name)
    }
    val subtitle = withSendingState(paidBy, expense.isUnsent)
    PlazaListRow(
        title = expense.title,
        subtitle = subtitle,
        onClick = onClick,
        onClickLabel = stringResource(Res.string.group_details_edit_expense_action),
        // One TalkBack element: "Hotel, 2 nights, Paid by you, ₴ 1 600,00".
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

private val previewState = GroupDetailsUiState(
    isLoading = false,
    name = "Weekend in Lviv",
    balance = BalanceUi.YouAreOwed("+₴ 230,00"),
    members = listOf(
        MemberItem("me", "Dmytro", isMe = true, balance = BalanceUi.YouAreOwed("+₴ 230,00")),
        MemberItem("andrii", "Andrii", isMe = false, canRemove = true, balance = BalanceUi.YouOwe("−₴ 1 230,00")),
        MemberItem("olena", "Olena", isMe = false, balance = BalanceUi.YouAreOwed("+₴ 1 000,00")),
        MemberItem("taras", "Taras", isMe = false),
    ),
    transfers = listOf(
        TransferItem("andrii", PersonUi.Member("Andrii"), "olena", PersonUi.Member("Olena"), "₴ 1 000,00"),
        TransferItem("andrii", PersonUi.Member("Andrii"), "me", PersonUi.You, "₴ 230,00"),
    ),
    settlements = listOf(SettlementItem("s1", PersonUi.Member("Taras"), PersonUi.You, "₴ 400,00")),
    expenses = listOf(
        ExpenseItem("3", "Museum tickets", "₴ 1 200,00", PersonUi.Member("Taras")),
        ExpenseItem("2", "Dinner at the market square", "₴ 2 680,00", PersonUi.Member("Olena")),
        ExpenseItem("1", "Hotel, 2 nights", "₴ 1 600,00", PersonUi.You),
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
private fun GroupDetailsUnsentPreview() {
    PreviewScreen(
        previewState.copy(
            expenses = previewState.expenses.mapIndexed { index, expense -> expense.copy(isUnsent = index == 0) },
            settlements = previewState.settlements.map { it.copy(isUnsent = true) },
            hasLostChanges = true,
        ),
        dark = false,
    )
}

@Preview
@Composable
private fun GroupDetailsNoExpensesPreview() {
    PreviewScreen(
        previewState.copy(
            balance = BalanceUi.Settled,
            transfers = emptyList(),
            expenses = emptyList(),
            settlements = emptyList(),
        ),
        dark = true,
    )
}

@Preview
@Composable
private fun GroupDetailsLoadingPreview() {
    PreviewScreen(GroupDetailsUiState(isLoading = true), dark = false)
}
