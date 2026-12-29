package io.github.patrikstar.plaza.server.loans

import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationRequest
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanRejections
import io.github.patrikstar.plaza.feature.loans.contract.LoansApiErrorCodes
import io.github.patrikstar.plaza.server.common.ApiException
import io.github.patrikstar.plaza.server.common.BANK_NAME
import io.github.patrikstar.plaza.server.common.EntryKind
import io.github.patrikstar.plaza.server.common.ExchangeRates
import io.github.patrikstar.plaza.server.common.LedgerAccount
import io.github.patrikstar.plaza.server.common.LedgerEntry
import io.github.patrikstar.plaza.server.common.VerifiedIdentities
import io.github.patrikstar.plaza.server.common.bankDay
import io.github.patrikstar.plaza.server.common.beginsAt
import io.github.patrikstar.plaza.server.common.conflict
import io.github.patrikstar.plaza.server.common.notFound
import io.github.patrikstar.plaza.server.common.repeatEvery
import io.github.patrikstar.plaza.server.common.tryNow
import io.github.patrikstar.plaza.server.common.uuid
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import io.github.patrikstar.plaza.shared.kernel.Money
import io.ktor.http.HttpStatusCode
import java.time.Clock
import java.util.UUID
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinLocalDate
import org.slf4j.LoggerFactory

/** From the form to the money on the account (ADR-055). Every request can be repeated. */
internal class LoanApplications(
    private val store: LoansStore,
    private val changes: LoanChanges,
    private val identities: VerifiedIdentities,
    private val rates: ExchangeRates,
    private val clock: Clock,
) {
    suspend fun apply(userId: UUID, applicationId: String, request: LoanApplicationRequest) {
        val id = uuid(applicationId)
        val terms = request.validated(store.transaction { terms() })
        if (identities.nameOf(userId) == null) throw identityRequired()
        changes.change(userId) {
            records.findApplication(id)?.let { existing ->
                if (!existing.isFor(userId, request)) throw idempotencyConflict()
                return@change
            }
            val now = clock.millis()
            if (currentAccount(terms.currency) == null) throw currentRequired()
            val isWaiting = records.applicationsOf(userId).any { it.currency == terms.currency && it.isWaitingAt(now) }
            if (isWaiting || terms.currency in records.openCurrenciesOf(userId)) throw alreadyOpen()
            val application = LoanApplication(
                id = id,
                userId = userId,
                currency = terms.currency,
                amountMinor = request.amountMinor,
                months = request.months,
                rateBasisPoints = terms.rateBasisPoints,
                sentAt = now,
                income = Income(request.incomeMinor, request.employment, now + ANSWERED_IN.inWholeMilliseconds),
            )
            if (!records.addApplication(application)) throw idempotencyConflict()
        }
    }

    suspend fun acceptOffer(userId: UUID, applicationId: String) {
        val id = uuid(applicationId)
        changes.change(userId) {
            val application = requireOwn(id)
            val now = clock.instant()
            if (application.status == LoanApplicationStatuses.APPROVED) return@change
            if (application.statusAt(now.toEpochMilli()) != LoanApplicationStatuses.OFFERED) throw offerGone()
            val today = now.bankDay().toKotlinLocalDate()
            if (records.loansOf(userId).any { it.isOverdue(today) }) throw overdue()
            val account = currentAccount(application.currency) ?: throw currentRequired()
            payOut(application, checkNotNull(application.offerMinor), account)
        }
    }

    suspend fun declineOffer(userId: UUID, applicationId: String) {
        val id = uuid(applicationId)
        changes.change(userId) {
            val application = requireOwn(id)
            if (application.status == LoanApplicationStatuses.DECLINED) return@change
            if (application.statusAt(clock.millis()) != LoanApplicationStatuses.OFFERED) throw offerGone()
            records.updateApplication(application.copy(status = LoanApplicationStatuses.DECLINED))
        }
    }

    suspend fun answerDue() = store.transaction { dueForAnswer(clock.millis(), AT_ONCE) }.forEach { due ->
        // One that can't be answered doesn't hold back the others.
        tryNow(logger, "The application ${due.id} waits for its answer") {
            try {
                answer(due)
            } catch (exception: ApiException) {
                // No exchange rate right now.
                store.transaction { answerLater(due.id, at = clock.millis() + RATE_RETRIED_IN.inWholeMilliseconds) }
                throw exception
            }
        }
    }

    private suspend fun answer(due: Owned) {
        // Asked outside the transaction: another server may be slow, and the lock would keep everything else waiting.
        val (currency, others) = store.transaction {
            findApplication(due.id)?.let { it.currency to openCurrenciesOf(due.userId) - it.currency }
        } ?: return
        val known = others.associateWith { rates.rate(from = it, to = currency) }
        changes.change(due.userId) {
            // Another server was faster, or the user is deleted.
            val application = records.findApplication(due.id) ?: return@change
            val income = application.income?.takeIf { it.decideAt <= clock.millis() } ?: return@change
            val loans = records.loansOf(userId).filter { it.isOpen }
            // A loan has begun a moment ago: its rate is there the next time.
            if (loans.any { it.currency !in known }) return@change
            answer(application, income, loans, known)
        }
    }

    private fun LoanChange.answer(
        application: LoanApplication,
        income: Income,
        loans: List<Loan>,
        rates: Map<Currency, ExchangeRate>,
    ) {
        val now = clock.instant()
        val today = now.bankDay().toKotlinLocalDate()
        val answer = answerTo(
            application = application,
            income = income,
            terms = records.terms().first { it.currency == application.currency },
            otherPaymentsMinor = loans.sumOf {
                rates.getValue(it.currency).convert(Money(it.paymentMinor, it.currency)).amountMinor
            },
            hasOverdueLoan = loans.any { it.isOverdue(today) },
        )
        val answered = application.copy(income = null)
        val account = currentAccount(application.currency)
        when {
            account == null -> reject(answered, LoanRejections.ACCOUNT_CLOSED)
            answer is LoanAnswer.Rejected -> reject(answered, answer.reason)
            answer is LoanAnswer.Offer -> records.updateApplication(
                answered.copy(
                    status = LoanApplicationStatuses.OFFERED,
                    offerMinor = answer.amountMinor,
                    offerEndsAt = now.toEpochMilli() + OFFERED_FOR.inWholeMilliseconds,
                ),
            )
            else -> payOut(answered, answered.amountMinor, account)
        }
    }

    private fun LoanChange.reject(application: LoanApplication, reason: String) = records.updateApplication(
        application.copy(status = LoanApplicationStatuses.REJECTED, rejection = reason),
    )

    /** The loan begins today, and its money is on the [current] account at once. */
    private fun LoanChange.payOut(application: LoanApplication, amountMinor: Long, current: LedgerAccount) {
        val account = money.openLoan(UUID.randomUUID(), userId, application.currency)
        money.add(account, LedgerEntry(-amountMinor, EntryKind.LoanPayout, current.name))
        money.add(current, LedgerEntry(amountMinor, EntryKind.LoanPayout, BANK_NAME))
        val loan = Loan(
            id = application.id,
            userId = userId,
            accountId = account.id,
            currency = application.currency,
            amountMinor = amountMinor,
            months = application.months,
            rateBasisPoints = application.rateBasisPoints,
            startedOn = clock.instant().bankDay().toKotlinLocalDate(),
        )
        records.updateApplication(application.copy(status = LoanApplicationStatuses.APPROVED))
        records.addLoan(loan, checkAt = loan.payments.first().dueOn.toJavaLocalDate().beginsAt())
        // They were counted without this loan, and the income isn't known any more.
        records.applicationsOf(userId).filter { it.status == LoanApplicationStatuses.OFFERED }.forEach {
            records.updateApplication(it.copy(status = LoanApplicationStatuses.EXPIRED))
        }
    }

    private fun LoanChange.requireOwn(id: UUID): LoanApplication =
        records.findApplication(id)?.takeIf { it.userId == userId } ?: throw notFound("This application")

    private companion object {
        const val AT_ONCE = 100
        val ANSWERED_IN = 3.seconds
        val OFFERED_FOR = 7.days
        val RATE_RETRIED_IN = 1.minutes
    }
}

/** What waits is in the database, so a restart loses nothing, and several servers can do this at once. */
internal suspend fun answerApplications(applications: LoanApplications): Nothing =
    repeatEvery(PERIOD, logger, "Loan applications wait for the next try") { applications.answerDue() }

/** Without the income: it may be forgotten already. */
private fun LoanApplication.isFor(userId: UUID, request: LoanApplicationRequest) = this.userId == userId &&
    currency.code == request.currency && amountMinor == request.amountMinor && months == request.months

private fun identityRequired() =
    ApiException(HttpStatusCode.Forbidden, LoansApiErrorCodes.IDENTITY_REQUIRED, "The identity isn't confirmed")

private fun currentRequired() = conflict(LoansApiErrorCodes.CURRENT_REQUIRED, "No account in this currency")

private fun alreadyOpen() = conflict(
    LoansApiErrorCodes.ALREADY_OPEN,
    "There is a loan or an application in this currency",
)

private fun idempotencyConflict() =
    conflict(LoansApiErrorCodes.IDEMPOTENCY_CONFLICT, "This id was used for something else")

private fun offerGone() = conflict(LoansApiErrorCodes.OFFER_GONE, "There is no offer to answer")

private fun overdue() = conflict(LoansApiErrorCodes.OVERDUE, "A payment is overdue")

private val PERIOD = 1.seconds
private val logger = LoggerFactory.getLogger("io.github.patrikstar.plaza.server.loans.LoanApplications")
