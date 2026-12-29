package io.github.patrikstar.plaza.feature.loans.data

import io.github.patrikstar.plaza.feature.loans.contract.LoanSchedule
import io.github.patrikstar.plaza.feature.loans.domain.CalculateLoanCost
import io.github.patrikstar.plaza.feature.loans.domain.LoanCost
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.datetime.LocalDate

/** Exactly what the server will ask for: it counts by the same [LoanSchedule]. */
internal object ContractLoanCost : CalculateLoanCost {
    /** Any day: the amounts don't depend on it. */
    private val startedOn = LocalDate(2027, 1, 1)

    override fun invoke(amount: Money, rateBasisPoints: Int, months: Int): LoanCost {
        val payments = LoanSchedule.payments(amount.amountMinor, rateBasisPoints, months, startedOn)
        return LoanCost(
            monthly = Money(payments.first().amountMinor, amount.currency),
            total = Money(payments.sumOf { it.amountMinor }, amount.currency),
        )
    }
}
