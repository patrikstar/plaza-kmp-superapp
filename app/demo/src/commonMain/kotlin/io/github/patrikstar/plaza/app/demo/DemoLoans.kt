package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationRequest
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanEmployments
import io.github.patrikstar.plaza.feature.loans.contract.LoanRejections
import io.github.patrikstar.plaza.feature.loans.contract.LoanSchedule
import io.github.patrikstar.plaza.feature.loans.contract.LoanTermsResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoansApiErrorCodes
import io.github.patrikstar.plaza.feature.loans.contract.LoansResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoansRules
import io.github.patrikstar.plaza.feature.loans.contract.LoansSignal
import io.github.patrikstar.plaza.feature.loans.contract.RepayLoanRequest
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate

/** Loans as in `server/loans` (ADR-055), with one on schedule. Payments of other loans don't count: there are no exchange rates. */
internal class DemoLoans(
    private val clock: Clock,
    private val today: LocalDate,
    private val accounts: DemoAccounts,
    private val happen: Happen,
) {
    private val loans = listOf(demoLoan(today)).associateByTo(LinkedHashMap()) { it.id }

    /** The last one in every currency, as the server shows them. */
    private val applications = LinkedHashMap<String, LoanApplicationResponse>()

    init {
        accounts.hasOpenLoanIn = ::hasOpenLoanIn
    }

    private fun hasOpenLoanIn(currency: String) = loans.values.any { it.currency == currency && it.repaidOn == null }

    fun answer(request: DemoRequest): DemoAnswer {
        val id = request.path.getOrNull(ID)
        return when (request.path.getOrNull(ID - 1)) {
            null -> DemoAnswer.ok(LoansResponse.serializer(), mine())
            "terms" -> DemoAnswer.ok(LoanTermsResponse.serializer(), LoanTermsResponse(demoLoanTerms))
            "applications" -> when (request.path.getOrNull(ID + 1)) {
                null -> apply(id ?: return DemoAnswer.notFound, request.read(LoanApplicationRequest.serializer()))
                "accepted" -> answerOffer(id) { payOut(it, checkNotNull(it.offerMinor)) }
                "declined" -> answerOffer(id) { save(it.closed(LoanApplicationStatuses.DECLINED)) }
                else -> DemoAnswer.notFound
            }
            else -> {
                val loan = loans[request.path[ID - 1]] ?: return DemoAnswer.notFound
                // Nothing is ever due here.
                if (id == "repaid") repay(loan, request.read(RepayLoanRequest.serializer())) else DemoAnswer.done
            }
        }
    }

    private fun mine() = LoansResponse(loans.values.map { it.toResponse(today) }, applications.values.toList())

    private fun apply(id: String, request: LoanApplicationRequest): DemoAnswer {
        val last = applications[request.currency]
        if (last?.id == id) return DemoAnswer.done
        if (accounts.findOpenIn(request.currency) == null) return conflict(LoansApiErrorCodes.CURRENT_REQUIRED)
        val isWaiting =
            last?.status == LoanApplicationStatuses.PENDING || last?.status == LoanApplicationStatuses.OFFERED
        if (isWaiting || hasOpenLoanIn(request.currency)) return conflict(LoansApiErrorCodes.ALREADY_OPEN)
        val application = LoanApplicationResponse(
            id = id,
            currency = request.currency,
            amountMinor = request.amountMinor,
            months = request.months,
            rateBasisPoints = demoLoanTerms.first { it.currency == request.currency }.rateBasisPoints,
            status = LoanApplicationStatuses.PENDING,
            sentAt = clock.now().toEpochMilliseconds(),
        )
        save(application)
        happen {
            delay(ANSWERED_IN)
            step {
                decide(application, request)
                LoansSignal.CHANGED
            }
        }
        return tellTheApp()
    }

    /** The rules of the server's `answerTo`. */
    private fun decide(application: LoanApplicationResponse, request: LoanApplicationRequest) {
        val affordable = request.incomeMinor * LoansRules.MAX_SHARE_OF_INCOME / 100

        fun fits(amountMinor: Long) =
            LoanSchedule.paymentMinor(amountMinor, application.rateBasisPoints, application.months) <= affordable

        val min = demoLoanTerms.first { it.currency == application.currency }.minAmountMinor
        val offer = generateSequence(application.amountMinor / OFFER_STEP * OFFER_STEP) { it - OFFER_STEP }
            .takeWhile { it >= min }
        when {
            accounts.findOpenIn(application.currency) == null -> reject(application, LoanRejections.ACCOUNT_CLOSED)
            request.employment == LoanEmployments.NOT_WORKING -> reject(application, LoanRejections.NOT_WORKING)
            fits(application.amountMinor) -> payOut(application, application.amountMinor)
            else -> {
                val fitting = offer.firstOrNull(::fits)
                    ?: return reject(application, LoanRejections.INCOME_TOO_LOW)
                save(
                    application.copy(
                        status = LoanApplicationStatuses.OFFERED,
                        offerMinor = fitting,
                        offerEndsAt = (clock.now() + OFFERED_FOR).toEpochMilliseconds(),
                    ),
                )
            }
        }
    }

    private fun reject(application: LoanApplicationResponse, reason: String) =
        save(application.closed(LoanApplicationStatuses.REJECTED).copy(rejection = reason))

    private fun payOut(application: LoanApplicationResponse, amountMinor: Long) {
        val account = checkNotNull(accounts.findOpenIn(application.currency))
        accounts.add(account.id, amountMinor, TransactionKinds.LOAN_PAYOUT, BANK_NAME)
        save(application.closed(LoanApplicationStatuses.APPROVED))
        loans[application.id] = DemoLoan(
            id = application.id,
            currency = application.currency,
            amountMinor = amountMinor,
            months = application.months,
            rateBasisPoints = application.rateBasisPoints,
            startedOn = today,
        )
    }

    private fun answerOffer(id: String?, change: (LoanApplicationResponse) -> Unit): DemoAnswer {
        val application = applications.values.firstOrNull { it.id == id } ?: return DemoAnswer.notFound
        if (application.status != LoanApplicationStatuses.OFFERED) return conflict(LoansApiErrorCodes.OFFER_GONE)
        if (accounts.findOpenIn(application.currency) == null) return conflict(LoansApiErrorCodes.CURRENT_REQUIRED)
        change(application)
        return tellTheApp()
    }

    private fun repay(loan: DemoLoan, request: RepayLoanRequest): DemoAnswer {
        if (loan.repaidOn != null) return DemoAnswer.done
        if (request.amountMinor != loan.payoffMinor(today)) return conflict(LoansApiErrorCodes.AMOUNT_CHANGED)
        val account = checkNotNull(accounts.findOpenIn(loan.currency))
        if (account.balanceMinor < request.amountMinor) return conflict(LoansApiErrorCodes.NOT_ENOUGH_MONEY)
        accounts.add(account.id, -request.amountMinor, TransactionKinds.LOAN_PAYMENT, BANK_NAME)
        loans[loan.id] = loan.copy(repaidOn = today)
        return tellTheApp()
    }

    private fun save(application: LoanApplicationResponse) {
        applications[application.currency] = application
    }

    private fun tellTheApp(): DemoAnswer {
        happen { step { LoansSignal.CHANGED } }
        return DemoAnswer.done
    }

    private companion object {
        /** `v1/loans/applications/{id}`, and `v1/loans/{id}/repaid` one to the left. */
        const val ID = 3
        const val OFFER_STEP = 100_00L
        val ANSWERED_IN = 3.seconds
        val OFFERED_FOR = 7.days
    }
}

private fun LoanApplicationResponse.closed(status: String) =
    copy(status = status, offerMinor = null, offerEndsAt = null)
