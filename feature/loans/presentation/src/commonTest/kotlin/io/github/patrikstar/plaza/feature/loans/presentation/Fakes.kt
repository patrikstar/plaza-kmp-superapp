package io.github.patrikstar.plaza.feature.loans.presentation

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.testing.eur
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.feature.accounts.api.BankAccount
import io.github.patrikstar.plaza.feature.accounts.api.BankCard
import io.github.patrikstar.plaza.feature.accounts.api.SavingsAccount
import io.github.patrikstar.plaza.feature.accounts.api.TransactionCursor
import io.github.patrikstar.plaza.feature.accounts.api.TransactionPage
import io.github.patrikstar.plaza.feature.accounts.api.TransactionQuery
import io.github.patrikstar.plaza.feature.loans.api.Loan
import io.github.patrikstar.plaza.feature.loans.api.LoanApplication
import io.github.patrikstar.plaza.feature.loans.api.LoanApplicationState
import io.github.patrikstar.plaza.feature.loans.api.LoanId
import io.github.patrikstar.plaza.feature.loans.api.LoanPayment
import io.github.patrikstar.plaza.feature.loans.api.LoanPaymentStatus
import io.github.patrikstar.plaza.feature.loans.api.LoanStatus
import io.github.patrikstar.plaza.feature.loans.api.MyLoans
import io.github.patrikstar.plaza.feature.loans.domain.CalculateLoanCost
import io.github.patrikstar.plaza.feature.loans.domain.LoanCost
import io.github.patrikstar.plaza.feature.loans.domain.LoanDraft
import io.github.patrikstar.plaza.feature.loans.domain.LoanTerms
import io.github.patrikstar.plaza.feature.loans.domain.LoansRepository
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.LocalDate

internal data object Home : Route

/** Without interest: only what the ViewModels do with it matters here. */
internal val plainCost = CalculateLoanCost { amount, _, months ->
    LoanCost(monthly = Money(amount.amountMinor / months, amount.currency), total = amount)
}

internal fun application(
    id: String = "a",
    amount: Money = uah(60_000_00),
    state: LoanApplicationState = LoanApplicationState.Pending,
) = LoanApplication(LoanId(id), amount, months = 12, rateBasisPoints = 2_400, LocalDate(2026, 12, 29), state)

/** Four payments of 100, the first on 3 November; [statuses] are of the first ones. */
internal fun loan(
    id: String = "a",
    status: LoanStatus = LoanStatus.Active,
    payoff: Money = uah(300_00),
    repaidOn: LocalDate? = null,
    vararg statuses: LoanPaymentStatus,
) = Loan(
    id = LoanId(id),
    amount = uah(390_00),
    months = 4,
    rateBasisPoints = 2_400,
    startedOn = LocalDate(2026, 10, 3),
    status = status,
    owed = uah(299_00),
    payoff = payoff,
    payments = listOf(
        LocalDate(2026, 11, 3),
        LocalDate(2026, 12, 3),
        LocalDate(2027, 1, 3),
        LocalDate(2027, 2, 3),
    ).mapIndexed { index, dueOn ->
        LoanPayment(index + 1, dueOn, uah(100_00), statuses.getOrNull(index) ?: LoanPaymentStatus.Planned)
    },
    repaidOn = repaidOn,
)

internal class FakeAccounts(vararg balances: Money) : AccountsSource {
    private val accounts = balances.map { BankAccount(AccountId(it.currency.code), "Account", "UA", it) }

    override fun observeAccounts() = flowOf(accounts)

    override fun observeSavings() = flowOf(emptyList<SavingsAccount>())

    override fun observeClosedAccounts() = flowOf(emptyList<BankAccount>())

    override fun observeCards() = flowOf(emptyList<BankCard>())

    override suspend fun transactionsPage(
        accountId: AccountId,
        query: TransactionQuery,
        after: TransactionCursor?,
        limit: Int,
    ): Outcome<TransactionPage> = error("Not read here")

    override fun observeHistoryChanges(accountId: AccountId) = emptyFlow<Unit>()

    override suspend fun refresh() = Outcome.Success(Unit)
}

/** With an [error] every change fails, after [onRequest]. */
internal class FakeLoansRepository(mine: MyLoans = MyLoans()) : LoansRepository {
    var refreshOutcome: Outcome<Unit> = Outcome.Success(Unit)
    var refreshes = 0

    override suspend fun refresh(): Outcome<Unit> {
        refreshes++
        return refreshOutcome
    }

    val mine = MutableStateFlow(mine)
    val requests = mutableListOf<String>()
    val drafts = mutableListOf<Pair<LoanId, LoanDraft>>()
    var error: String? = null
    var onRequest: () -> Unit = {}

    override fun observeLoans() = mine

    override fun observeKnown() = mine

    override fun observeTerms() = flowOf(
        listOf(
            LoanTerms(2_400, uah(5_000_00), uah(500_000_00)),
            LoanTerms(900, eur(200_00), eur(20_000_00)),
        ),
    )

    override suspend fun apply(id: LoanId, draft: LoanDraft): Outcome<Unit> {
        drafts += id to draft
        return answer("apply")
    }

    override suspend fun acceptOffer(id: LoanId) = answer("accept ${id.value}")

    override suspend fun declineOffer(id: LoanId) = answer("decline ${id.value}")

    override suspend fun payDue(id: LoanId) = answer("pay ${id.value}")

    override suspend fun repay(id: LoanId, payoff: Money) = answer("repay ${id.value} ${payoff.amountMinor}")

    private fun answer(request: String): Outcome<Unit> {
        requests += request
        onRequest()
        return error?.let { Outcome.Failure(AppError(it)) } ?: Outcome.Success(Unit)
    }
}
