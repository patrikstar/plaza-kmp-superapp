package io.github.patrikstar.plaza.feature.split.presentation.details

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

/** [isMe]: the UI shows a localized "You" instead of [name]. */
public data class MemberItem(
    val id: String,
    val name: String,
    val isMe: Boolean,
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
}

public sealed interface GroupDetailsEffect
