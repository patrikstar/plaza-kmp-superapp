package io.github.patrikstar.plaza.feature.loans.api

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlinx.coroutines.flow.Flow

/** My loans, to read (ADR-055). The server has them; the device keeps a copy, so they are there offline, too. */
public interface LoansSource {
    /** As far as this device knows, without asking the server: empty until they are loaded. Follows every change. */
    public fun observeKnown(): Flow<MyLoans>

    /** Brings what changed on the server here, for whoever asks for it. Changes also come by themselves. */
    public suspend fun refresh(): Outcome<Unit>
}

/**
 * @property loans repaid ones too, the oldest first.
 * @property applications the last one in each currency, whatever became of it.
 */
public data class MyLoans(val loans: List<Loan> = emptyList(), val applications: List<LoanApplication> = emptyList()) {
    /** Not paid back yet. */
    val open: List<Loan> get() = loans.filter { it.status != LoanStatus.Repaid }

    /** These wait for the bank's answer, or for mine. */
    val openApplications: List<LoanApplication> get() = applications.filter { it.isOpen }
}
