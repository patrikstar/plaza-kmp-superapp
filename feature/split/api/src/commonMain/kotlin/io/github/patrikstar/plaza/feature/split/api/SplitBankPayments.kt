package io.github.patrikstar.plaza.feature.split.api

import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow

/** Which payments of the bank Split already has (ADR-054), so none is counted twice. */
public fun interface SplitBankPaymentsSource {
    /** By [BankPayment.id]. A payment of which Split knows nothing isn't there. */
    public fun observeBankPayments(): Flow<Map<String, BankPaymentInSplit>>
}

public sealed interface BankPaymentInSplit {
    /** It is an expense of the group. */
    public data class Expense(
        val groupId: String,
        val groupName: String,
        val expenseId: String,
    ) : BankPaymentInSplit

    /** It paid a debt (ADR-030): it is not an expense of anybody. */
    public data object SettledDebt : BankPaymentInSplit
}

/** Opens Split for a payment of the bank. Whoever shows payments doesn't know Split's screens: the app graph implements it. */
public interface OpenSplit {
    /** Makes [payment] an expense: first the choice of a group, then the filled-in form. */
    public fun share(payment: BankPayment)

    public fun group(groupId: String)
}

/**
 * Money I spent, on its way to become an expense.
 *
 * @property id opaque to Split: the ledger line of a card payment, or the payment to a person.
 * @property amount what left the account, positive, in the account's currency.
 */
public data class BankPayment(
    val id: String,
    val title: String,
    val amount: Money,
) {
    init {
        require(amount.isPositive) { "A payment is positive, was $amount" }
    }
}
