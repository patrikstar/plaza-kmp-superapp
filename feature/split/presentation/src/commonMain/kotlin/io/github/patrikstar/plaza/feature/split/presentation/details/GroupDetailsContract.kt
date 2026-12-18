package io.github.patrikstar.plaza.feature.split.presentation.details

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.split.presentation.groups.BalanceUi

public data class GroupDetailsUiState(
    val isLoading: Boolean = true,
    val name: String = "",
    val balance: BalanceUi = BalanceUi.Settled,
    val members: List<MemberItem> = emptyList(),
    /** Newest first. */
    val expenses: List<ExpenseItem> = emptyList(),
) {
    val hasNoExpenses: Boolean get() = !isLoading && expenses.isEmpty()
}

/** [isMe]: the UI shows a localized "You" instead of [name]. [canRemove]: the UI offers "Remove". */
public data class MemberItem(
    val id: String,
    val name: String,
    val isMe: Boolean,
    val canRemove: Boolean = false,
)

/** [amount] is unsigned: the full amount paid. */
public data class ExpenseItem(
    val id: String,
    val title: String,
    val amount: String,
    val paidBy: PayerUi,
)

public sealed interface PayerUi {
    public data object You : PayerUi
    public data class Member(val name: String) : PayerUi
}

public sealed interface GroupDetailsIntent {
    public data object BackClicked : GroupDetailsIntent

    public data object AddExpenseClicked : GroupDetailsIntent

    /** Opens the expense for editing. */
    public data class ExpenseClicked(val expenseId: String) : GroupDetailsIntent

    public data object AddMemberClicked : GroupDetailsIntent

    /** Asks first: opens [GroupDetailsDialog.ConfirmRemoveMember]. */
    public data class RemoveMemberClicked(val memberId: String) : GroupDetailsIntent

    /** A choice in [GroupDetailsDialog.ConfirmRemoveMember]; closes the dialog. */
    public data class RemoveMemberConfirmed(val memberId: String, val shares: RemovedMemberShares) : GroupDetailsIntent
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
