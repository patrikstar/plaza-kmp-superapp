package io.github.patrikstar.plaza.feature.loans.data

import app.cash.turbine.test
import io.github.patrikstar.plaza.app.database.testing.inMemoryDatabase
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.feature.loans.api.LoanApplicationState
import io.github.patrikstar.plaza.feature.loans.api.LoanId
import io.github.patrikstar.plaza.feature.loans.api.LoanPaymentStatus
import io.github.patrikstar.plaza.feature.loans.api.LoanRejection
import io.github.patrikstar.plaza.feature.loans.api.LoanStatus
import io.github.patrikstar.plaza.feature.loans.api.MyLoans
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationRequest
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanEmployments
import io.github.patrikstar.plaza.feature.loans.contract.LoanPaymentResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanPaymentStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanRejections
import io.github.patrikstar.plaza.feature.loans.contract.LoanResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanTermResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanTermsResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoansApiErrorCodes
import io.github.patrikstar.plaza.feature.loans.contract.LoansResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoansRules
import io.github.patrikstar.plaza.feature.loans.domain.LoanDraft
import io.github.patrikstar.plaza.feature.loans.domain.LoanEmployment
import io.github.patrikstar.plaza.feature.loans.domain.LoanRules
import io.github.patrikstar.plaza.feature.loans.domain.LoansErrorCodes
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class ServerLoansRepositoryTest {
    private val database = inMemoryDatabase()
    private val userId = MutableStateFlow<String?>("me")
    private val server = FakeLoansServer()
    private val repository = ServerLoansRepository(
        server = server,
        dao = database.loansDao(),
        transactions = database.transactions(),
        currentUser = object : CurrentUser {
            override val id = userId
        },
    )

    @AfterTest
    fun close() = database.close()

    @Test
    fun aLoanHasItsPaymentsInOrder() = runTest {
        server.loans = listOf(overdueLoan)
        server.applications = listOf(application(LoanApplicationStatuses.APPROVED))

        val loan = repository.observeLoans().first().loans.single()
        assertEquals(listOf(1, 2, 3, 4), loan.payments.map { it.number })
        assertEquals(LoanStatus.Overdue, loan.status)
        assertEquals(uah(200_00), loan.due, "The overdue one and today's")
        assertEquals(2 to LoanPaymentStatus.Overdue, loan.nextPayment?.let { it.number to it.status })
        assertEquals(LocalDate(2026, 11, 3), loan.payments.first().paidOn)
        assertEquals(uah(299_00) to uah(300_00), loan.owed to loan.payoff)
    }

    @Test
    fun everyAnswerOfTheBankIsUnderstood() = runTest {
        suspend fun state(response: LoanApplicationResponse): LoanApplicationState? {
            server.applications = listOf(response)
            repository.declineOffer(LoanId("none")).getOrThrow()
            return repository.observeKnown().first().applications.singleOrNull()?.state
        }
        assertEquals(LoanApplicationState.Pending, state(application(LoanApplicationStatuses.PENDING)))
        assertEquals(
            // 22:30 UTC is the next day in Kyiv.
            LoanApplicationState.Offered(uah(5_000_00), endsOn = LocalDate(2027, 1, 6)),
            state(
                application(LoanApplicationStatuses.OFFERED)
                    .copy(offerMinor = 5_000_00, offerEndsAt = 1_799_188_200_000),
            ),
        )
        listOf(
            LoanRejections.OVERDUE_LOAN to LoanRejection.OverdueLoan,
            LoanRejections.NOT_WORKING to LoanRejection.NotWorking,
            LoanRejections.INCOME_TOO_LOW to LoanRejection.IncomeTooLow,
            LoanRejections.ACCOUNT_CLOSED to LoanRejection.AccountClosed,
            "brand_new" to null,
        ).forEach { (key, reason) ->
            assertEquals(
                LoanApplicationState.Rejected(reason),
                state(application(LoanApplicationStatuses.REJECTED).copy(rejection = key)),
            )
        }
        assertEquals(LoanApplicationState.Declined, state(application(LoanApplicationStatuses.DECLINED)))
        assertEquals(LoanApplicationState.Expired, state(application(LoanApplicationStatuses.EXPIRED)))
        assertEquals(null, state(application("brand_new")))
    }

    @Test
    fun whatIsKnownOpensWithoutAConnection() = runTest {
        server.failure = ClientErrorCodes.NO_CONNECTION
        assertFailsWith<Exception>("Not loaded isn't none") { repository.observeLoans().first() }
        assertFailsWith<Exception> { repository.observeTerms().first() }
        assertEquals(MyLoans(), repository.observeKnown().first())

        server.failure = null
        server.applications = listOf(application(LoanApplicationStatuses.PENDING))
        repository.observeLoans().first()
        repository.observeTerms().first()
        server.failure = ClientErrorCodes.NO_CONNECTION

        assertEquals(1, repository.observeLoans().first().applications.size)
        assertEquals(listOf(Currency.UAH, Currency.EUR), repository.observeTerms().first().map { it.currency })
    }

    @Test
    fun anApplicationGoesToTheServerAndShows() = runTest {
        val draft = LoanDraft(uah(60_000_00), months = 12, uah(30_000_00), LoanEmployment.SelfEmployed)
        repository.apply(LoanId("a"), draft).getOrThrow()

        val request = checkNotNull(server.lastRequest)
        assertEquals(
            listOf<Any>("UAH", 60_000_00L, 12, 30_000_00L, LoanEmployments.SELF_EMPLOYED),
            listOf(request.currency, request.amountMinor, request.months, request.incomeMinor, request.employment),
        )
        assertEquals(LoanId("a"), repository.observeKnown().first().applications.single().id)

        server.failure = ClientErrorCodes.NO_CONNECTION
        assertIs<Outcome.Failure>(repository.apply(LoanId("b"), draft))
    }

    /** The older payments may be made although the last one couldn't be. */
    @Test
    fun aRefusedPaymentStillBringsWhatHasChanged() = runTest {
        server.loans = listOf(overdueLoan)
        server.applications = listOf(application(LoanApplicationStatuses.APPROVED))
        repository.observeLoans().first()

        server.refusal = LoansErrorCodes.NOT_ENOUGH_MONEY
        server.loans = listOf(overdueLoan.copy(owedMinor = 199_00))
        val outcome = repository.payDue(LoanId("a"))

        assertEquals(LoansErrorCodes.NOT_ENOUGH_MONEY, assertIs<Outcome.Failure>(outcome).error.code)
        assertEquals(uah(199_00), repository.observeKnown().first().loans.single().owed)
    }

    @Test
    fun theServersSignalRefreshes() = runTest {
        server.applications = listOf(application(LoanApplicationStatuses.PENDING))
        backgroundScope.launch { repository.run() }

        repository.observeKnown().test {
            var shown = awaitItem()
            while (shown.openApplications.isEmpty()) shown = awaitItem()
            server.signals.subscriptionCount.first { it > 0 }
            server.applications = listOf(application(LoanApplicationStatuses.DECLINED))
            server.signals.emit(Unit)
            while (shown.openApplications.isNotEmpty()) shown = awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun nothingIsSavedAfterASignOut() = runTest {
        server.loans = listOf(overdueLoan)
        server.onRequest = { userId.value = null }
        repository.payDue(LoanId("a"))

        assertEquals(MyLoans(), repository.observeKnown().first())
    }

    @Test
    fun theCostIsWhatTheServerAsksFor() {
        val cost = ContractLoanCost(uah(60_000_00), rateBasisPoints = 2_400, months = 12)

        assertEquals(uah(5_673_58), cost.monthly)
        // Twelve of them, less what the last one doesn't need.
        assertEquals(true, cost.total.amountMinor in 12 * 5_673_58L - 12..12 * 5_673_58L)
    }

    @Test
    fun theRulesAreTheServers() {
        assertEquals(LoansRules.MONTHS, LoanRules.MONTHS)
        assertEquals(LoansRules.MAX_INCOME_MINOR, LoanRules.MAX_INCOME_MINOR)
        assertEquals(LoanEmployments.ALL.size, LoanEmployment.entries.size)
        assertEquals(LoansApiErrorCodes.CURRENT_REQUIRED, LoansErrorCodes.CURRENT_REQUIRED)
        assertEquals(LoansApiErrorCodes.ALREADY_OPEN, LoansErrorCodes.ALREADY_OPEN)
        assertEquals(LoansApiErrorCodes.OFFER_GONE, LoansErrorCodes.OFFER_GONE)
        assertEquals(LoansApiErrorCodes.OVERDUE, LoansErrorCodes.OVERDUE)
        assertEquals(LoansApiErrorCodes.NOT_ENOUGH_MONEY, LoansErrorCodes.NOT_ENOUGH_MONEY)
        assertEquals(LoansApiErrorCodes.AMOUNT_CHANGED, LoansErrorCodes.AMOUNT_CHANGED)
    }
}

private fun uah(minor: Long) = Money(minor, Currency.UAH)

private val overdueLoan = LoanResponse(
    id = "a",
    currency = "UAH",
    amountMinor = 390_00,
    months = 4,
    rateBasisPoints = 2_400,
    startedOn = "2026-10-03",
    status = LoanStatuses.OVERDUE,
    owedMinor = 299_00,
    payoffMinor = 300_00,
    payments = listOf(
        LoanPaymentResponse(4, "2027-02-03", 99_00, LoanPaymentStatuses.PLANNED),
        LoanPaymentResponse(3, "2027-01-03", 100_00, LoanPaymentStatuses.DUE),
        LoanPaymentResponse(2, "2026-12-03", 100_00, LoanPaymentStatuses.OVERDUE),
        LoanPaymentResponse(1, "2026-11-03", 100_00, LoanPaymentStatuses.PAID, paidOn = "2026-11-03"),
    ),
)

private fun application(status: String, id: String = "a") = LoanApplicationResponse(
    id = id,
    currency = "UAH",
    amountMinor = 60_000_00,
    months = 12,
    rateBasisPoints = 2_400,
    status = status,
    sentAt = 1_798_500_000_000,
)

/** With a [failure] every request fails, with a [refusal] only the changes. */
private class FakeLoansServer : LoansServer {
    var loans = emptyList<LoanResponse>()
    var applications = emptyList<LoanApplicationResponse>()
    var failure: String? = null
    var refusal: String? = null
    var onRequest: () -> Unit = {}
    var lastRequest: LoanApplicationRequest? = null
    val signals = MutableSharedFlow<Unit>()

    private fun <T> answer(refusal: String? = null, value: () -> T): Outcome<T> {
        onRequest()
        return (failure ?: refusal)?.let { Outcome.Failure(AppError(it)) } ?: Outcome.Success(value())
    }

    override suspend fun loans() = answer { LoansResponse(loans, applications) }

    override suspend fun terms() = answer {
        LoanTermsResponse(
            listOf(
                LoanTermResponse("UAH", 2_400, 5_000_00, 500_000_00),
                LoanTermResponse("EUR", 900, 200_00, 20_000_00),
            ),
        )
    }

    override suspend fun apply(id: String, application: LoanApplicationRequest) = answer(refusal) {
        lastRequest = application
        applications = listOf(application(LoanApplicationStatuses.PENDING, id))
    }

    override suspend fun acceptOffer(id: String) = answer(refusal) { }

    override suspend fun declineOffer(id: String) = answer(refusal) { }

    override suspend fun payDue(id: String) = answer(refusal) { }

    override suspend fun repay(id: String, payoffMinor: Long) = answer(refusal) { }

    override suspend fun listen(onChange: suspend () -> Unit) = signals.collect { onChange() }
}
