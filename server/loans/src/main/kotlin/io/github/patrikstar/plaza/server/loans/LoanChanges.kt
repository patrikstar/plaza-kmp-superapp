package io.github.patrikstar.plaza.server.loans

import io.github.patrikstar.plaza.feature.loans.contract.LoansSignal
import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.LedgerAccount
import io.github.patrikstar.plaza.server.common.LedgerWriter
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.OpenLoans
import io.github.patrikstar.plaza.shared.kernel.Currency
import java.util.UUID

/** Runs changes to somebody's loans while nobody else can touch their money or their loans. */
internal class LoanChanges(
    private val store: LoansStore,
    private val ledger: Ledger,
    private val live: LiveConnections,
) {
    suspend fun <R> change(userId: UUID, block: LoanChange.() -> R): R {
        val (result, changedOwners) = store.transaction {
            var result: Result<R>? = null
            val changedOwners = ledger.change(setOf(userId)) {
                result = Result.success(LoanChange(records = this@transaction, userId, ledger, money = this).block())
            }
            checkNotNull(result).getOrThrow() to changedOwners
        }
        // After the transaction: whoever hears of the change must find it.
        ledger.announce(changedOwners)
        live.send(userId, LoansSignal.CHANGED)
        return result
    }
}

/** Works inside [LoanChanges.change] only. */
internal class LoanChange(
    val records: LoansRecords,
    val userId: UUID,
    private val ledger: Ledger,
    val money: LedgerWriter,
) {
    /** The open current account that loans in [currency] are paid to and from. */
    fun currentAccount(currency: Currency): LedgerAccount? =
        ledger.openAccounts(userId).firstOrNull { it.currency == currency }

    fun accountOf(loan: Loan): LedgerAccount =
        checkNotNull(ledger.findLoan(loan.accountId)) { "The loan ${loan.id} has no account" }
}

internal class LoansNotPaidBack(private val ledger: Ledger) : OpenLoans {

    override fun currenciesOf(userId: UUID): Set<Currency> {
        // Whoever pays out a loan needs this lock first.
        ledger.change(setOf(userId)) {}
        return LoansRecords.openCurrenciesOf(userId)
    }
}
