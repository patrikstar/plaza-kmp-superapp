package io.github.patrikstar.plaza.server.loans

import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationRequest
import io.github.patrikstar.plaza.feature.loans.contract.LoanEmployments
import io.github.patrikstar.plaza.feature.loans.contract.LoansRules
import io.github.patrikstar.plaza.server.common.invalid
import io.github.patrikstar.plaza.server.common.validationFailed

/** The [terms] it is asked under; throws when the form can't have sent it. */
internal fun LoanApplicationRequest.validated(terms: List<LoanTerms>): LoanTerms {
    val found = terms.firstOrNull { it.currency.code == currency }
    val errors = listOfNotNull(
        invalid("currency") { found == null },
        invalid("amountMinor") { found != null && amountMinor !in found.minMinor..found.maxMinor },
        invalid("months") { months !in LoansRules.MONTHS },
        invalid("incomeMinor") { incomeMinor !in 0..LoansRules.MAX_INCOME_MINOR },
        invalid("employment") { employment !in LoanEmployments.ALL },
    )
    if (found == null || errors.isNotEmpty()) throw validationFailed(errors)
    return found
}
