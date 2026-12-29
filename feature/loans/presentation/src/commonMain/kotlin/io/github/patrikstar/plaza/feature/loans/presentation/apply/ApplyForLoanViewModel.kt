package io.github.patrikstar.plaza.feature.loans.presentation.apply

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.rateText
import io.github.patrikstar.plaza.core.presentation.format.toUi
import io.github.patrikstar.plaza.feature.accounts.api.AccountsRoute
import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.feature.loans.api.LoanApplicationState
import io.github.patrikstar.plaza.feature.loans.api.LoanId
import io.github.patrikstar.plaza.feature.loans.api.LoansRoute
import io.github.patrikstar.plaza.feature.loans.api.MyLoans
import io.github.patrikstar.plaza.feature.loans.domain.CalculateLoanCost
import io.github.patrikstar.plaza.feature.loans.domain.LoanDraft
import io.github.patrikstar.plaza.feature.loans.domain.LoanEmployment
import io.github.patrikstar.plaza.feature.loans.domain.LoanRules
import io.github.patrikstar.plaza.feature.loans.domain.LoanTerms
import io.github.patrikstar.plaza.feature.loans.domain.LoansErrorCodes
import io.github.patrikstar.plaza.feature.loans.domain.LoansRepository
import io.github.patrikstar.plaza.feature.loans.presentation.toUi
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.combine

/** Asking for a loan (ADR-055). What it costs is shown before anything is sent. The income stays out of the state. */
public class ApplyForLoanViewModel internal constructor(
    private val repository: LoansRepository,
    accounts: AccountsSource,
    private val calculateCost: CalculateLoanCost,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<ApplyForLoanUiState, ApplyForLoanIntent, ApplyForLoanEffect>(
    ApplyForLoanUiState(monthChoices = LoanRules.MONTHS, months = DEFAULT_MONTHS),
) {
    private var amount = ""
    private var income = ""
    private var bank: Bank? = null
    private var sent: Sent? = null
    private var showsErrors = false
    private var isSending = false

    init {
        combine(repository.observeTerms(), repository.observeLoans(), accounts.observeAccounts()) { terms, mine, open ->
            Bank(terms, mine, accountCurrencies = open.map { it.currency }.toSet())
        }.observeScreenContent(onBack = { navigator.back() }, onValue = ::show)
    }

    override fun onIntent(intent: ApplyForLoanIntent) {
        when (intent) {
            is ApplyForLoanIntent.CurrencySelected -> if (intent.currencyCode in currentState.currencies) {
                update { copy(currencyCode = intent.currencyCode) }
            }
            is ApplyForLoanIntent.AmountChanged -> {
                amount = intent.amount
                update { this }
            }
            is ApplyForLoanIntent.MonthsSelected -> if (intent.months in LoanRules.MONTHS) {
                update { copy(months = intent.months) }
            }
            is ApplyForLoanIntent.IncomeChanged -> {
                income = intent.income
                update { this }
            }
            is ApplyForLoanIntent.EmploymentSelected -> update { copy(employment = intent.employment) }
            ApplyForLoanIntent.ObstacleClicked -> openObstacle()
            ApplyForLoanIntent.ApplyClicked -> apply()
            is ApplyForLoanIntent.RepaidLoanClicked -> navigator.navigate(LoansRoute.Loan(intent.loanId))
            ApplyForLoanIntent.BackClicked -> navigator.back()
        }
    }

    /** Not while the application is on its way: it would be in its own way for a moment. */
    private fun show(bank: Bank) {
        this.bank = bank
        if (isSending) return
        update {
            val currencies = bank.terms.map { it.currency }
            // The first one that something can be asked for in.
            val first = currencies.firstOrNull { bank.obstacleIn(it) == null } ?: currencies.firstOrNull()
            copy(
                isLoading = false,
                currencies = currencies.map { it.code },
                currencyCode = currencyCode.ifEmpty { first?.code.orEmpty() },
                repaid = bank.mine.loans.mapNotNull { loan ->
                    loan.repaidOn?.let { loan to it }
                }.sortedByDescending { (_, repaidOn) -> repaidOn }.map { (loan, repaidOn) ->
                    RepaidLoanItem(loan.id.value, moneyFormatter.formatAbsolute(loan.amount), repaidOn.toUi())
                },
            )
        }
    }

    /** Applies [transform], then everything that follows from the currency and the fields. */
    private fun update(transform: ApplyForLoanUiState.() -> ApplyForLoanUiState) = reduce {
        val changed = transform()
        val terms = termsIn(changed.currencyCode) ?: return@reduce changed
        val parsed = parseAmount(terms)
        val valid = (parsed as? AmountParseResult.Valid)?.money
        val lendable = valid?.takeIf { it in terms.min..terms.max }
        changed.copy(
            terms = LoanTermsUi(
                rate = rateText(terms.rateBasisPoints),
                min = moneyFormatter.formatAbsolute(terms.min),
                max = moneyFormatter.formatAbsolute(terms.max),
            ),
            cost = lendable?.let { calculateCost(it, terms.rateBasisPoints, changed.months).toUi(moneyFormatter) },
            obstacle = bank?.obstacleIn(terms.currency),
            lastRejection = bank?.rejectionIn(terms.currency),
            amountError = (parsed as? AmountParseResult.Invalid)?.error?.takeIf { showsErrors },
            isAmountOutOfLimits = showsErrors && valid != null && lendable == null,
            incomeError = incomeError(terms.currency)?.takeIf { showsErrors },
            isEmploymentMissing = showsErrors && changed.employment == null,
        )
    }

    private fun termsIn(currencyCode: String): LoanTerms? =
        bank?.terms?.firstOrNull { it.currency.code == currencyCode }

    private fun parseAmount(terms: LoanTerms): AmountParseResult = AmountParser.parse(amount, terms.currency)

    private fun parseIncome(currency: Currency): AmountParseResult =
        AmountParser.parse(income, currency, LoanRules.MAX_INCOME_MINOR)

    private fun incomeError(currency: Currency): AmountInputError? =
        (parseIncome(currency) as? AmountParseResult.Invalid)?.error

    private fun apply() {
        if (isSending || !currentState.canApply) return
        showsErrors = true
        update { this }
        val draft = currentState.toDraft() ?: return
        val id = idFor(draft)
        isSending = true
        launchWithLoading {
            try {
                repository.apply(id, draft)
                    .onSuccess { navigator.replaceCurrent(LoansRoute.Application(id.value)) }
                    .onError { error ->
                        when (error.code) {
                            LoansErrorCodes.ALREADY_OPEN, LoansErrorCodes.CURRENT_REQUIRED ->
                                showDialog(ApplyForLoanDialog.NotPossibleNow)
                            else -> showError(error)
                        }
                    }
            } finally {
                isSending = false
                bank?.let(::show)
            }
        }
    }

    /** The same id for another try of the same, so an application whose answer was lost isn't sent twice. */
    private fun idFor(draft: LoanDraft): LoanId {
        val content = listOf(draft.amount, draft.months, draft.income, draft.employment)
        val last = sent?.takeIf { it.content == content } ?: Sent(content, LoanId(Uuid.random().toString()))
        sent = last
        return last.id
    }

    /** `null` while something is missing or wrong. */
    private fun ApplyForLoanUiState.toDraft(): LoanDraft? {
        val terms = termsIn(currencyCode) ?: return null
        return LoanDraft(
            amount = (parseAmount(terms) as? AmountParseResult.Valid)?.money?.takeIf { it in terms.min..terms.max }
                ?: return null,
            months = months,
            income = (parseIncome(terms.currency) as? AmountParseResult.Valid)?.money ?: return null,
            employment = employment?.toDomain() ?: return null,
        )
    }

    private fun openObstacle() {
        val bank = bank ?: return
        val currency = termsIn(currentState.currencyCode)?.currency ?: return
        val route = when (bank.obstacleIn(currency)) {
            LoanObstacle.NoAccount -> AccountsRoute.OpenAccount
            LoanObstacle.LoanOpen -> bank.openLoanIn(currency)?.let { LoansRoute.Loan(it.id.value) }
            LoanObstacle.ApplicationOpen ->
                bank.openApplicationIn(currency)?.let { LoansRoute.Application(it.id.value) }
            null -> null
        }
        route?.let(navigator::navigate)
    }

    /** What decides whether something can be asked for. */
    private class Bank(val terms: List<LoanTerms>, val mine: MyLoans, private val accountCurrencies: Set<Currency>) {
        fun openLoanIn(currency: Currency) = mine.open.firstOrNull { it.amount.currency == currency }

        fun openApplicationIn(currency: Currency) =
            mine.openApplications.firstOrNull { it.amount.currency == currency }

        fun obstacleIn(currency: Currency): LoanObstacle? = when {
            currency !in accountCurrencies -> LoanObstacle.NoAccount
            openLoanIn(currency) != null -> LoanObstacle.LoanOpen
            openApplicationIn(currency) != null -> LoanObstacle.ApplicationOpen
            else -> null
        }

        fun rejectionIn(currency: Currency): LastRejectionUi? {
            val last = mine.applications.firstOrNull { it.amount.currency == currency } ?: return null
            val rejected = last.state as? LoanApplicationState.Rejected ?: return null
            return LastRejectionUi(rejected.reason.toUi(), last.sentOn.toUi())
        }
    }

    private class Sent(val content: List<Any>, val id: LoanId)

    private companion object {
        const val DEFAULT_MONTHS = 12
    }
}

private fun LoanEmploymentUi.toDomain(): LoanEmployment = when (this) {
    LoanEmploymentUi.Employed -> LoanEmployment.Employed
    LoanEmploymentUi.SelfEmployed -> LoanEmployment.SelfEmployed
    LoanEmploymentUi.Retired -> LoanEmployment.Retired
    LoanEmploymentUi.Student -> LoanEmployment.Student
    LoanEmploymentUi.NotWorking -> LoanEmployment.NotWorking
}
