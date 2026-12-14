package io.github.patrikstar.plaza.feature.split.presentation.details

import io.github.patrikstar.plaza.feature.split.presentation.groups.BalanceUi

/**
 * Group details screen contract (ADR-005). Same rules as the groups list: plain types, formatted amounts,
 * no UI copy (the UI localizes "You", "Paid by …", "Settled up").
 * A failed load and a missing group are blocking dialogs over the skeleton, not fields here (ADR-017).
 */
public data class GroupDetailsUiState(
    /** No content yet: the UI shows a skeleton. */
    val isLoading: Boolean = true,
    val name: String = "",
    val balance: BalanceUi = BalanceUi.Settled,
    val members: List<MemberItem> = emptyList(),
    /** Newest first. */
    val expenses: List<ExpenseItem> = emptyList(),
) {
    /** The group exists but has no expenses yet. */
    val hasNoExpenses: Boolean get() = !isLoading && expenses.isEmpty()
}

/** [isMe]: the UI shows a localized "You" instead of [name]. Members are ordered: me first, then by name. */
public data class MemberItem(
    val id: String,
    val name: String,
    val isMe: Boolean,
)

/** One expense row: "Hotel, 2 nights · Paid by you · ₴ 1 600,00". [amount] is unsigned: the full amount paid. */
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
    /** The toolbar's back arrow (Compose). System back / swipe-back are handled by the platform + Navigator. */
    public data object BackClicked : GroupDetailsIntent

    /** Opens the "Add expense" sheet for this group. */
    public data object AddExpenseClicked : GroupDetailsIntent
}

/** No one-off effects yet. Kept so the screen follows the MVI contract. */
public sealed interface GroupDetailsEffect
