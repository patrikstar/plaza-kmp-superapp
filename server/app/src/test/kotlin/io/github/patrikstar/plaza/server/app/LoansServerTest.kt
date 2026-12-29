package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.accounts.contract.AccountsApiErrorCodes
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsSignal
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationRequest
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanEmployments
import io.github.patrikstar.plaza.feature.loans.contract.LoanPaymentStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanRejections
import io.github.patrikstar.plaza.feature.loans.contract.LoanResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanSchedule
import io.github.patrikstar.plaza.feature.loans.contract.LoanStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanTermResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanTermsResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoansApiErrorCodes
import io.github.patrikstar.plaza.feature.loans.contract.LoansResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoansSignal
import io.github.patrikstar.plaza.feature.loans.contract.RepayLoanRequest
import io.github.patrikstar.plaza.feature.profile.contract.DeleteProfileRequest
import io.github.patrikstar.plaza.feature.profile.contract.ProfileApiErrorCodes
import io.github.patrikstar.plaza.feature.transfers.contract.OwnTransferRequest
import io.github.patrikstar.plaza.server.common.bankDay
import io.github.patrikstar.plaza.server.common.beginsAt
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import io.ktor.websocket.close
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout

/** Loans on the real server and PostgreSQL, with a clock that jumps over the months (ADR-055). Needs Docker. */
class LoansServerTest {

    @Test
    fun anApprovedLoanIsOnTheAccountAtOnce() = bankWithClock {
        val olena = olena()
        val account = olena.opened("Main", "UAH")
        val before = olena.balance()
        val live = olena.connect()
        // It says that it is there.
        live.nextText()
        val id = UUID.randomUUID().toString()
        repeat(2) { olena.apply(yearly, id).expect(HttpStatusCode.NoContent) }
        assertEquals(LoansSignal.CHANGED, live.nextText())
        assertProblem(olena.apply(yearly), HttpStatusCode.Conflict, LoansApiErrorCodes.ALREADY_OPEN)
        assertProblem(
            olena.apply(yearly.with(amountMinor = 50_000_00), id),
            HttpStatusCode.Conflict,
            LoansApiErrorCodes.IDEMPOTENCY_CONFLICT,
        )

        assertEquals(LoanApplicationStatuses.APPROVED, olena.answered(id).status)
        val signals = mutableSetOf(live.nextText())
        while (AccountsSignal.CHANGED !in signals) signals += live.nextText()
        live.close()

        val loan = olena.loans().loans.single()
        assertEquals(id to LoanStatuses.ACTIVE, loan.id to loan.status)
        assertEquals(60_000_00L to 60_000_00L, loan.owedMinor to loan.payoffMinor)
        assertEquals(12, loan.payments.size)
        assertEquals(PAYMENT, loan.payments.first().amountMinor)
        assertEquals(today().plusMonths(1).toString(), loan.payments.first().dueOn)

        // The account of the loan itself is nobody's business.
        val changes = olena.changes()
        assertEquals(listOf(account.id), changes.accounts.map { it.id })
        assertEquals(before + 60_000_00, olena.balance())
        assertEquals(
            listOf(TransactionKinds.LOAN_PAYOUT to 60_000_00L),
            changes.transactions.drop(1).map { it.kind to it.amountMinor },
        )
    }

    @Test
    fun aLoanKeepsItsAccountAndTheProfile() = bankWithClock {
        val olena = olena()
        val account = olena.opened("Main", "UAH")
        olena.borrow(yearly)

        assertProblem(olena.close(account), HttpStatusCode.Conflict, AccountsApiErrorCodes.LOAN_OPEN)
        assertProblem(
            olena.call(HttpMethod.Post, "/v1/profile/delete", DeleteProfileRequest(Person.PASSWORD)),
            HttpStatusCode.Conflict,
            ProfileApiErrorCodes.LOAN_OPEN,
        )
    }

    @Test
    fun theAnswerFollowsFromTheRules() = bankWithClock {
        val olena = olena()
        assertProblem(olena.apply(yearly), HttpStatusCode.Conflict, LoansApiErrorCodes.CURRENT_REQUIRED)
        olena.opened("Main", "UAH")
        olena.opened("Euros", "EUR")

        suspend fun rejection(request: LoanApplicationRequest) = olena.answered(olena.applied(request)).rejection
        assertEquals(LoanRejections.NOT_WORKING, rejection(yearly.with(employment = LoanEmployments.NOT_WORKING)))
        assertEquals(LoanRejections.INCOME_TOO_LOW, rejection(yearly.with(incomeMinor = 1_000_00)))
        // Forty percent is enough to the last kopeck; a kopeck less isn't.
        val justEnough = (PAYMENT * 100 + 39) / 40
        val offered = olena.answered(olena.applied(yearly.with(incomeMinor = justEnough - 3)))
        assertEquals(LoanApplicationStatuses.OFFERED to 59_900_00L, offered.status to offered.offerMinor)
        olena.answer(offered.id, "declined").expect(HttpStatusCode.NoContent)
        olena.borrow(yearly.with(incomeMinor = justEnough))

        // The payment in hryvnias counts at two cents each, as the bank's rate says.
        val inEuros = LoanApplicationRequest("EUR", 1_000_00, 12, 0, LoanEmployments.EMPLOYED)
        val euroPayment = LoanSchedule.paymentMinor(1_000_00, 9_00, 12)
        val together = euroPayment + PAYMENT / 50
        assertEquals(
            LoanApplicationStatuses.OFFERED,
            olena.answered(olena.applied(inEuros.with(incomeMinor = together * 100 / 40 - 10))).status,
        )
        olena.answer(olena.loans().applications.last().id, "declined").expect(HttpStatusCode.NoContent)
        olena.borrow(inEuros.with(incomeMinor = together * 100 / 40 + 10))
        assertEquals(setOf("UAH", "EUR"), olena.loans().loans.map { it.currency }.toSet())
    }

    @Test
    fun anOfferIsAcceptedOrEnds() = bankWithClock {
        val olena = olena()
        olena.opened("Main", "UAH")
        val before = olena.balance()
        val first = olena.answered(olena.applied(tooMuch))
        assertEquals(LoanApplicationStatuses.OFFERED, first.status)
        assertProblem(olena.apply(yearly), HttpStatusCode.Conflict, LoansApiErrorCodes.ALREADY_OPEN)
        assertProblem(taras().answer(first.id, "accepted"), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        assertEquals(before, olena.balance())

        clock.moveTo(Instant.ofEpochMilli(checkNotNull(first.offerEndsAt)))
        val later = olena()
        assertEquals(LoanApplicationStatuses.EXPIRED, later.loans().applications.single().status)
        assertProblem(later.answer(first.id, "accepted"), HttpStatusCode.Conflict, LoansApiErrorCodes.OFFER_GONE)

        val second = later.answered(later.applied(tooMuch))
        repeat(2) { later.answer(second.id, "accepted").expect(HttpStatusCode.NoContent) }
        assertProblem(later.answer(second.id, "declined"), HttpStatusCode.Conflict, LoansApiErrorCodes.OFFER_GONE)
        assertEquals(second.offerMinor, later.loans().loans.single().amountMinor)
        assertEquals(before + checkNotNull(second.offerMinor), later.balance())
        assertEquals(LoanApplicationStatuses.APPROVED, later.loans().applications.single().status)
    }

    @Test
    fun theLoanIsPaidEveryMonthUntilNothingIsOwed() = bankWithClock {
        val olena = olena()
        olena.opened("Main", "UAH")
        val before = olena.balance()
        val loan = olena.borrow(yearly.with(months = 6))

        loan.payments.dropLast(1).forEach { payment ->
            clock.moveTo(beginningOf(payment.dueOn))
            val paid = olena().loanWhen { it.payments[payment.number - 1].status == LoanPaymentStatuses.PAID }
            assertEquals(payment.dueOn, paid.payments[payment.number - 1].paidOn)
        }
        clock.moveTo(beginningOf(loan.payments.last().dueOn))
        val later = olena()
        val repaid = later.loanWhen { it.status == LoanStatuses.REPAID }

        assertEquals(0L to 0L, repaid.owedMinor to repaid.payoffMinor)
        assertEquals(6, repaid.payments.size)
        assertEquals(before + 60_000_00 - loan.payments.sumOf { it.amountMinor }, later.balance())
        // Nothing holds the money any more, and another loan is possible.
        later.apply(yearly).expect(HttpStatusCode.NoContent)
    }

    @Test
    fun missedPaymentsAddUpAndTheOldestIsPaidFirst() = bankWithClock {
        val olena = olena()
        val account = olena.opened("Main", "UAH")
        val savings = olena.openedSavings("UAH")
        val loan = olena.borrow(yearly)
        olena.transfer(OwnTransferRequest(account.id, savings.id, olena.balance())).expect(HttpStatusCode.NoContent)

        // On the day itself it is only due.
        clock.moveTo(beginningOf(loan.payments[0].dueOn))
        val onTheDay = olena().loans().loans.single()
        assertEquals(LoanStatuses.ACTIVE to LoanPaymentStatuses.DUE, onTheDay.status to onTheDay.payments[0].status)

        clock.moveTo(beginningOf(loan.payments[1].dueOn).plusSeconds(DAY))
        val late = olena()
        val overdue = late.loanWhen { it.status == LoanStatuses.OVERDUE }
        assertEquals(
            listOf(LoanPaymentStatuses.OVERDUE, LoanPaymentStatuses.OVERDUE, LoanPaymentStatuses.PLANNED),
            overdue.payments.take(3).map { it.status },
        )
        assertProblem(late.settle(loan), HttpStatusCode.Conflict, LoansApiErrorCodes.NOT_ENOUGH_MONEY)

        // Enough for one of the two.
        late.transfer(OwnTransferRequest(savings.id, account.id, PAYMENT + 1)).expect(HttpStatusCode.NoContent)
        assertProblem(late.settle(loan), HttpStatusCode.Conflict, LoansApiErrorCodes.NOT_ENOUGH_MONEY)
        val half = late.loans().loans.single()
        assertEquals(LoanStatuses.OVERDUE, half.status)
        assertEquals(
            listOf(LoanPaymentStatuses.PAID, LoanPaymentStatuses.OVERDUE),
            half.payments.take(2).map { it.status },
        )

        // Nothing new is lent meanwhile, in any currency.
        late.opened("Euros", "EUR")
        val another = LoanApplicationRequest("EUR", 1_000_00, 12, 9_000_00, LoanEmployments.EMPLOYED)
        assertEquals(LoanRejections.OVERDUE_LOAN, late.answered(late.applied(another)).rejection)

        late.transfer(OwnTransferRequest(savings.id, account.id, PAYMENT)).expect(HttpStatusCode.NoContent)
        repeat(2) { late.settle(loan).expect(HttpStatusCode.NoContent) }
        assertEquals(LoanStatuses.ACTIVE, late.loans().loans.single().status)
        assertEquals(1, late.balance(account.id))
    }

    @Test
    fun anOverduePaymentIsTriedAgainEveryHour() = bankWithClock {
        val olena = olena()
        val account = olena.opened("Main", "UAH")
        val savings = olena.openedSavings("UAH")
        val loan = olena.borrow(yearly)
        olena.transfer(OwnTransferRequest(account.id, savings.id, olena.balance())).expect(HttpStatusCode.NoContent)
        clock.moveTo(beginningOf(loan.payments[0].dueOn).plusSeconds(DAY))
        val late = olena()
        // The first try after the jump.
        late.loanWhen { it.status == LoanStatuses.OVERDUE }
        delay(SEVERAL_ROUNDS)
        late.transfer(OwnTransferRequest(savings.id, account.id, PAYMENT)).expect(HttpStatusCode.NoContent)
        delay(SEVERAL_ROUNDS)
        assertEquals(LoanStatuses.OVERDUE, late.loans().loans.single().status)

        clock.moveTo(clock.instant().plusSeconds(HOUR))
        olena().loanWhen { it.status == LoanStatuses.ACTIVE }
    }

    @Test
    fun everythingIsPaidBackEarly() = bankWithClock {
        val olena = olena()
        olena.opened("Main", "UAH")
        val before = olena.balance()
        val loan = olena.borrow(yearly)
        clock.moveTo(beginningOf(loan.payments[0].dueOn))
        olena().loanWhen { it.payments[0].status == LoanPaymentStatuses.PAID }
        clock.moveTo(beginningOf(loan.payments[0].dueOn).plusSeconds(10 * DAY))

        val later = olena()
        val current = later.loans().loans.single()
        assertEquals(60_000_00 + 1_200_00 - PAYMENT, current.owedMinor)
        assertProblem(
            later.repay(loan, current.owedMinor),
            HttpStatusCode.Conflict,
            LoansApiErrorCodes.AMOUNT_CHANGED,
        )
        assertProblem(taras().repay(loan, current.payoffMinor), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        repeat(2) { later.repay(loan, current.payoffMinor).expect(HttpStatusCode.NoContent) }

        val repaid = later.loans().loans.single()
        assertEquals(LoanStatuses.REPAID to 1, repaid.status to repaid.payments.size)
        assertEquals(before + 60_000_00 - PAYMENT - current.payoffMinor, later.balance())
        // About a third of a month at two percent.
        val interest = current.payoffMinor - current.owedMinor
        assertEquals(true, interest in 340_00..400_00, "$interest")
    }

    @Test
    fun everythingWrongIsNamed() = bankWithClock {
        val olena = olena()
        olena.opened("Main", "UAH")
        val wrong = LoanApplicationRequest("GBP", 0, 7, -1, "pirate")
        assertEquals(
            listOf("currency", "months", "incomeMinor", "employment").associateWith { ValidationCodes.INVALID_FORMAT },
            olena.apply(wrong).fieldErrors(),
        )
        listOf(4_999_99L, 500_000_01L).forEach {
            assertEquals(
                mapOf("amountMinor" to ValidationCodes.INVALID_FORMAT),
                olena.apply(yearly.with(amountMinor = it)).fieldErrors(),
            )
        }
        assertEquals(
            LoanTermsResponse(
                listOf(
                    LoanTermResponse("UAH", 24_00, 5_000_00, 500_000_00),
                    LoanTermResponse("EUR", 9_00, 200_00, 20_000_00),
                    LoanTermResponse("USD", 11_00, 200_00, 20_000_00),
                ),
            ),
            olena.call(HttpMethod.Get, "$LOANS/terms").read<LoanTermsResponse>(),
        )
        val unknown = olena.signUp("Nadia")
        assertProblem(unknown.apply(yearly), HttpStatusCode.Forbidden, LoansApiErrorCodes.IDENTITY_REQUIRED)
    }
}

/** An access token is over when the [clock] jumps, so everybody signs in again after that. */
private class BankWithClock(
    val clock: MovableClock,
    val olena: suspend () -> Person,
    val taras: suspend () -> Person,
) {
    fun today(): LocalDate = clock.instant().bankDay()
}

private fun bankWithClock(test: suspend BankWithClock.() -> Unit) = withPostgres { postgres ->
    withMailpit { mailpit ->
        withRates { ratesUrl ->
            testApplication {
                val clock = MovableClock()
                serverOn(postgres, mailpit, ratesUrl, clock)
                listOf("Olena", "Taras").forEach { postgres.confirmIdentity(signUp(mailpit, it), it) }
                val mailbox = Mailbox { mailpit.lastCode() }
                BankWithClock(
                    clock = clock,
                    olena = { signIn(mailbox, "olena@example.com") },
                    taras = { signIn(mailbox, "taras@example.com") },
                ).test()
            }
        }
    }
}

private fun beginningOf(day: String): Instant = Instant.ofEpochMilli(LocalDate.parse(day).beginsAt())

private fun LoanApplicationRequest.with(
    amountMinor: Long = this.amountMinor,
    months: Int = this.months,
    incomeMinor: Long = this.incomeMinor,
    employment: String = this.employment,
) = LoanApplicationRequest(currency, amountMinor, months, incomeMinor, employment)

internal suspend fun Person.apply(
    request: LoanApplicationRequest,
    id: String = UUID.randomUUID().toString(),
): HttpResponse = call(HttpMethod.Put, "$LOANS/applications/$id", request)

/** The id of the application. */
internal suspend fun Person.applied(request: LoanApplicationRequest): String =
    UUID.randomUUID().toString().also { apply(request, it).expect(HttpStatusCode.NoContent) }

internal suspend fun Person.loans(): LoansResponse = call(HttpMethod.Get, LOANS).read()

/** The application [id] with the bank's answer. */
internal suspend fun Person.answered(id: String): LoanApplicationResponse = withTimeout(20.seconds) {
    var application = loans().applications.single { it.id == id }
    while (application.status == LoanApplicationStatuses.PENDING) {
        delay(50.milliseconds)
        application = loans().applications.single { it.id == id }
    }
    application
}

internal suspend fun Person.borrow(request: LoanApplicationRequest): LoanResponse {
    val id = applied(request)
    assertEquals(LoanApplicationStatuses.APPROVED, answered(id).status)
    return loans().loans.single { it.id == id }
}

internal suspend fun Person.repay(loan: LoanResponse, amountMinor: Long): HttpResponse =
    call(HttpMethod.Put, "$LOANS/${loan.id}/repaid", RepayLoanRequest(amountMinor))

private suspend fun Person.answer(applicationId: String, answer: String): HttpResponse =
    call(HttpMethod.Put, "$LOANS/applications/$applicationId/$answer")

private suspend fun Person.settle(loan: LoanResponse): HttpResponse =
    call(HttpMethod.Put, "$LOANS/${loan.id}/due-paid")

/** The only loan, as soon as it is as [expected]. */
private suspend fun Person.loanWhen(expected: (LoanResponse) -> Boolean): LoanResponse = withTimeout(20.seconds) {
    var loan = loans().loans.single()
    while (!expected(loan)) {
        delay(50.milliseconds)
        loan = loans().loans.single()
    }
    loan
}

private suspend fun Person.balance(accountId: String): Long =
    changes().accounts.single { it.id == accountId }.balanceMinor

private const val LOANS = "/v1/loans"
private const val HOUR = 3_600L
private const val DAY = 24 * HOUR
private const val PAYMENT = 5_673_58L
private val SEVERAL_ROUNDS = 2.seconds
private val yearly = LoanApplicationRequest("UAH", 60_000_00, 12, 100_000_00, LoanEmployments.EMPLOYED)
private val tooMuch = LoanApplicationRequest("UAH", 60_000_00, 12, 10_000_00, LoanEmployments.EMPLOYED)
