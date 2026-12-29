package io.github.patrikstar.plaza.feature.loans.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.loans.api.LoanId
import io.github.patrikstar.plaza.feature.loans.api.LoansSource
import io.github.patrikstar.plaza.feature.loans.api.MyLoans
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow

/** The user's loans and applications (ADR-055). The server has them, and the device a complete copy. */
public interface LoansRepository : LoansSource {
    /**
     * Shows what is known and asks the server for what is new. Fails when they were never loaded and can't be now: "not
     * loaded" is never shown as "none".
     */
    public fun observeLoans(): Flow<MyLoans>

    /** What can be asked for, one for each currency. It fails as [observeLoans] does. */
    public fun observeTerms(): Flow<List<LoanTerms>>

    /**
     * Asks for a loan under a new [id]; it can be repeated with the same one. The answer comes a few seconds later to
     * [observeLoans]. Fails with a code of [LoansErrorCodes], among others.
     */
    public suspend fun apply(id: LoanId, draft: LoanDraft): Outcome<Unit>

    /** The money is on the account when it succeeds. It can be repeated. */
    public suspend fun acceptOffer(id: LoanId): Outcome<Unit>

    /** It can be repeated. */
    public suspend fun declineOffer(id: LoanId): Outcome<Unit>

    /**
     * Pays everything that is due now. Fails with [LoansErrorCodes.NOT_ENOUGH_MONEY] when one payment is left; the older ones may be paid
     * even so.
     */
    public suspend fun payDue(id: LoanId): Outcome<Unit>

    /**
     * Pays everything back at once.
     *
     * @param payoff the amount the user has agreed to. [LoansErrorCodes.AMOUNT_CHANGED] when it is another one by now; the
     *   new one is in [observeLoans] then.
     */
    public suspend fun repay(id: LoanId, payoff: Money): Outcome<Unit>
}
