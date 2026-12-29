package io.github.patrikstar.plaza.feature.split.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.ModalRoute
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.split.api.BankPayment

/**
 * Public, not `internal` (ADR-008): the SwiftUI app maps routes to views in Swift. Sealed, so SKIE makes an
 * exhaustive Swift enum and a new screen without a view breaks the Swift build.
 */
public sealed interface SplitRoute : Route {
    public data object Groups : SplitRoute

    public data class GroupDetails(val groupId: String) : SplitRoute

    /** Both open the expense form; the route is its ViewModel's parameter. */
    public sealed interface ExpenseForm : SplitRoute, ModalRoute {
        public val groupId: String
    }

    /** With a [payment] of the bank the form is filled in from it (ADR-054). */
    public data class AddExpense(
        override val groupId: String,
        val payment: BankPayment? = null,
    ) : ExpenseForm

    public data class EditExpense(override val groupId: String, val expenseId: String) : ExpenseForm

    /** A new group opens; with a [payment] of the bank its expense form does. */
    public data class CreateGroup(val payment: BankPayment? = null) : SplitRoute, ModalRoute

    /** Which group a [payment] of the bank becomes an expense of (ADR-054). */
    public data class ChooseGroup(val payment: BankPayment) : SplitRoute, ModalRoute

    /** Both open the member sheet; the route is its ViewModel's parameter. */
    public sealed interface MemberForm : SplitRoute, ModalRoute {
        public val groupId: String
    }

    public data class AddMember(override val groupId: String) : MemberForm

    /** Somebody with an account is asked to be [memberId], who is only a name so far (ADR-053). */
    public data class InviteMember(override val groupId: String, val memberId: String) : MemberForm

    /** The QR code that lets whoever scans it join the group (ADR-053). */
    public data class GroupCode(val groupId: String) : SplitRoute

    /** The camera looks for such a code. */
    public data object ScanCode : SplitRoute

    /** The group that a scanned [code] leads to. */
    public data class JoinGroup(val code: String) : SplitRoute

    /** [fromId] pays [toId]; the route is its ViewModel's parameter (three strings can't be told apart by type). */
    public data class SettleUp(val groupId: String, val fromId: String, val toId: String) : SplitRoute, ModalRoute
}
