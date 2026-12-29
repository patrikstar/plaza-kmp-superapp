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
    /** The server didn't take something I did here (ADR-053); shown until [GroupDetailsIntent.LostChangesSeen]. */
    val hasLostChanges: Boolean = false,
) {
    val hasNoExpenses: Boolean get() = !isLoading && expenses.isEmpty()

    /** Budget imports my shares of the expenses (ADR-026): offered once there is any expense. */
    val canMoveToBudget: Boolean get() = !isLoading && expenses.isNotEmpty()
}

/**
 * [isMe]: the UI shows a localized "You" instead of [name]. [canRemove]: the UI offers "Remove".
 * [status] is about their account, [canWithdraw] offers to take their invitation back.
 * [balance]: [BalanceUi.YouAreOwed] — the group owes this member, [BalanceUi.YouOwe] — they owe the group.
 */
public data class MemberItem(
    val id: String,
    val name: String,
    val isMe: Boolean,
    val canRemove: Boolean = false,
    val balance: BalanceUi = BalanceUi.Settled,
    val status: MemberStatus = MemberStatus.NameOnly,
    val canWithdraw: Boolean = false,
)

/** What a member has to do with Plaza (ADR-053). */
public enum class MemberStatus {
    /** Has an account, and may remove the others. */
    Owner,

    /** Has an account. */
    Joined,

    /** Somebody was asked to be them, and hasn't answered. */
    Invited,

    /** Only a name: somebody can be invited to be them. */
    NameOnly,
}

/** [from] pays [to] [amount] (unsigned, formatted). */
public data class TransferItem(
    val fromId: String,
    val from: PersonUi,
    val toId: String,
    val to: PersonUi,
    val amount: String,
)

/**
 * [from] paid [to] [amount] (unsigned, formatted). [isUnsent]: only on this device so far. [canDelete]: the UI offers "Delete";
 * not for one that the bank made.
 */
public data class SettlementItem(
    val id: String,
    val from: PersonUi,
    val to: PersonUi,
    val amount: String,
    val isUnsent: Boolean = false,
    val canDelete: Boolean = true,
)

/** [amount] is unsigned: the full amount paid. [changedBy]: who changed it last, if anybody has. [isUnsent]: it, or my change to it, is only on this device so far. */
public data class ExpenseItem(
    val id: String,
    val title: String,
    val amount: String,
    val paidBy: PersonUi,
    val isUnsent: Boolean = false,
    val changedBy: PersonUi? = null,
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

    /** Opens the QR code that others can join with. */
    public data object ShowCodeClicked : GroupDetailsIntent

    public data object LostChangesSeen : GroupDetailsIntent

    /** Opens "Settle up" for a suggested transfer. */
    public data class TransferClicked(val fromId: String, val toId: String) : GroupDetailsIntent

    /** Asks first: opens [GroupDetailsDialog.ConfirmRemoveMember]. */
    public data class RemoveMemberClicked(val memberId: String) : GroupDetailsIntent

    /** A choice in [GroupDetailsDialog.ConfirmRemoveMember]; closes the dialog. */
    public data class RemoveMemberConfirmed(val memberId: String, val shares: RemovedMemberShares) : GroupDetailsIntent

    /** Opens the sheet that asks for the email of a [MemberStatus.NameOnly]. */
    public data class InviteMemberClicked(val memberId: String) : GroupDetailsIntent

    /** Asks first: opens [GroupDetailsDialog.ConfirmWithdraw]. */
    public data class WithdrawInvitationClicked(val memberId: String) : GroupDetailsIntent

    public data class WithdrawInvitationConfirmed(val memberId: String) : GroupDetailsIntent

    /** Asks first: opens [GroupDetailsDialog.ConfirmDeletePayment]. */
    public data class DeletePaymentClicked(val settlementId: String) : GroupDetailsIntent

    public data class DeletePaymentConfirmed(val settlementId: String) : GroupDetailsIntent

    /** Asks first: opens [GroupDetailsDialog.ConfirmLeave]. */
    public data object LeaveClicked : GroupDetailsIntent

    public data object LeaveConfirmed : GroupDetailsIntent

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

    public data class ConfirmWithdraw(val memberId: String, val name: String) : GroupDetailsDialog

    public data class ConfirmDeletePayment(val settlementId: String) : GroupDetailsDialog

    /** [balance]: a warning, unless it is settled. [endsGroup]: nobody else has an account, so it is deleted for good. */
    public data class ConfirmLeave(val balance: BalanceUi, val endsGroup: Boolean) : GroupDetailsDialog
}

public sealed interface GroupDetailsEffect
