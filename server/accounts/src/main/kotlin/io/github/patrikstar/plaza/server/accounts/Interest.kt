package io.github.patrikstar.plaza.server.accounts

import io.github.patrikstar.plaza.feature.accounts.contract.AccountsSignal
import io.github.patrikstar.plaza.feature.accounts.contract.BalanceChange
import io.github.patrikstar.plaza.feature.accounts.contract.SavingsInterest
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.repeatEvery
import io.github.patrikstar.plaza.server.common.tryNow
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.toJavaZoneId
import kotlinx.datetime.toKotlinLocalDate
import org.slf4j.LoggerFactory

/**
 * Pays savings their interest when a month is over (ADR-055). It is counted from the ledger, so nothing has to run in between;
 * after a long stop every missed month is paid, one after another.
 */
internal class InterestPayments(
    private val store: AccountsStore,
    private val live: LiveConnections,
    private val clock: Clock,
) {
    suspend fun payDue() = store.transaction { dueForInterest(clock.millis(), AT_ONCE) }.forEach { account ->
        // One that can't be paid doesn't hold back the others.
        tryNow(logger, "The savings ${account.id} wait for their interest") { pay(account.userId, account.id) }
    }

    private suspend fun pay(userId: UUID, accountId: UUID) {
        val isPaid = store.transaction {
            val customer = lockCustomers(setOf(userId))[userId] ?: return@transaction false
            // Closed, or another server was faster.
            val account = findAccount(accountId)?.takeIf { it.isOpen } ?: return@transaction false
            val dueAt = Instant.ofEpochMilli(checkNotNull(account.savings).interestDueAt)
            if (dueAt > clock.instant()) return@transaction false
            payInterest(customer, account, until = dueAt, clock)
            setInterestDueAt(accountId, nextMonthBegins(dueAt))
            saveVersion(customer)
            customer.isChanged
        }
        if (isPaid) live.send(userId, AccountsSignal.CHANGED)
    }

    private companion object {
        const val AT_ONCE = 100
    }
}

/** For the days from the beginning of the first unpaid month that are over at [until]. Nothing earned, nothing written. */
internal fun AccountsRecords.payInterest(customer: Customer, account: AccountRecord, until: Instant, clock: Clock) {
    val terms = checkNotNull(account.savings) { "${account.id} earns no interest" }
    val lastDay = until.bankDay()
    val earned = SavingsInterest.earnedMinor(
        changes = movements(account.id, until = until.toEpochMilli())
            .map { BalanceChange(Instant.ofEpochMilli(it.occurredAt).bankDay().toKotlinLocalDate(), it.amountMinor) },
        rateBasisPoints = terms.rateBasisPoints,
        from = Instant.ofEpochMilli(terms.interestDueAt).bankDay().minusMonths(1).toKotlinLocalDate(),
        until = lastDay.toKotlinLocalDate(),
    )
    if (earned > 0) addLine(customer.newLine(account.id, earned, TransactionKinds.INTEREST, BANK_NAME, clock))
}

/** The first moment of the month after the one [moment] is in. */
internal fun nextMonthBegins(moment: Instant): Long =
    moment.bankDay().withDayOfMonth(1).plusMonths(1).atStartOfDay(bankZone).toInstant().toEpochMilli()

private fun Instant.bankDay(): LocalDate = LocalDate.ofInstant(this, bankZone)

/** What is due is in the database, so a restart loses nothing, and several servers can do this at once. */
internal suspend fun payInterest(payments: InterestPayments): Nothing =
    repeatEvery(PERIOD, logger, "Interest waits for the next try") { payments.payDue() }

private val PERIOD = 1.seconds
private val bankZone = SavingsInterest.TIME_ZONE.toJavaZoneId()
private val logger = LoggerFactory.getLogger("io.github.patrikstar.plaza.server.accounts.Interest")
