package io.github.patrikstar.plaza.feature.split.presentation.details

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.split.presentation.groups.BalanceUi

public data class GroupDetailsUiState(
    val isLoading: Boolean = true,
    val name: String = "",
    val balance: BalanceUi = BalanceUi.Settled,
    val members: List<MemberItem> = emptyList(),
    /** "Who pays whom" to settle the group (ADR-020); empty when everyone is settled. */
    val transfers: List<TransferItem> = emptyList(),
    /** Newest first. */
    val expenses: List<ExpenseItem> = emptyList(),
    /** Recorded payments between members, newest first. */
    val settlements: List<SettlementItem> = emptyList(),
) {
    val hasNoExpenses: Boolean get() = !isLoading && expenses.isEmpty()

    /** Budget imports my shares of the expenses (ADR-026): offered once there is any expense. */
    val canMoveToBudget: Boolean get() = !isLoading && expenses.isNotEmpty()
}

/**
 * [isMe]: the UI shows a localized "You" instead of [name]. [canRemove]: the UI offers "Remove".
 * [balance]: [BalanceUi.YouAreOwed] — the group owes this member, [BalanceUi.YouOwe] — they owe the group.
 */
public data class MemberItem(
    val id: String,
    val name: String,
    val isMe: Boolean,
    val canRemove: Boolean = false,
    val balance: BalanceUi = BalanceUi.Settled,
)

/** [from] pays [to] [amount] (unsigned, formatted). */
public data class TransferItem(
    val fromId: String,
    val from: PersonUi,
    val toId: String,
    val to: PersonUi,
    val amount: String,
)

/** [from] paid [to] [amount] (unsigned, formatted). */
public data class SettlementItem(
    val id: String,
    val from: PersonUi,
    val to: PersonUi,
    val amount: String,
)

/** [amount] is unsigned: the full amount paid. */
public data class ExpenseItem(
    val id: String,
    val title: String,
    val amount: String,
    val paidBy: PersonUi,
)

/** A member as the UI names them: me as a localized "You". */
public sealed interface PersonUi {
    public data object You : PersonUi
    public data class Member(val name: String) : PersonUi
}

public sealed interface GroupDetailsIntent {
    public data object BackClicked : GroupDetailsIntent

    public data object AddExpenseClicked : GroupDetailsIntent

    /** Opens the expense for editing. */
    public data class ExpenseClicked(val expenseId: String) : GroupDetailsIntent

    public data object AddMemberClicked : GroupDetailsIntent

    /** Opens "Settle up" for a suggested transfer. */
    public data class TransferClicked(val fromId: String, val toId: String) : GroupDetailsIntent

    /** Asks first: opens [GroupDetailsDialog.ConfirmRemoveMember]. */
    public data class RemoveMemberClicked(val memberId: String) : GroupDetailsIntent

    /** A choice in [GroupDetailsDialog.ConfirmRemoveMember]; closes the dialog. */
    public data class RemoveMemberConfirmed(val memberId: String, val shares: RemovedMemberShares) : GroupDetailsIntent

    /** Opens the chat with the group's members. */
    public data object ChatClicked : GroupDetailsIntent

    /** Opens Budget's import for this group; ignored while [GroupDetailsUiState.canMoveToBudget] is false. */
    public data object MoveToBudgetClicked : GroupDetailsIntent
}

/** What happens to a removed member's shares of expenses (ADR-020). */
public enum class RemovedMemberShares {
    /** Split among the other participants of each expense. */
    Redistribute,

    /** Stay: their balance is unchanged and can still be settled. */
    Keep,
}

public sealed interface GroupDetailsDialog : ScreenDialog.FeatureDialog {
    /** Offers both [RemovedMemberShares] options and Cancel. */
    public data class ConfirmRemoveMember(val memberId: String, val name: String) : GroupDetailsDialog
}

public sealed interface GroupDetailsEffect
