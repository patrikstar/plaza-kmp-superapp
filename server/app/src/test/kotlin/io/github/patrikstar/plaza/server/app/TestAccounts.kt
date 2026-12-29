package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.accounts.contract.AccountResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationRequest
import io.github.patrikstar.plaza.feature.loans.contract.LoanEmployments
import io.github.patrikstar.plaza.feature.transfers.contract.OwnTransferRequest
import io.github.patrikstar.plaza.server.common.Mail
import io.github.patrikstar.plaza.server.common.Mailer
import io.github.patrikstar.plaza.server.common.bankZone
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.install
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.net.URI
import java.sql.Connection
import java.sql.DriverManager
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.koin.dsl.module
import org.koin.ktor.plugin.Koin

/**
 * Empties the local database and fills it with people to try the app as (`docs/guides/run-server.md`):
 * `./gradlew :server:app:seedTestAccounts`. It is among the tests, so the server never ships with it.
 */
fun main() {
    val config = serverConfig()
    seedTestAccounts(config.database)
    println("Done: ${TestAccounts.ALL.joinToString()}. Their password is in docs/guides/run-server.md.")
}

internal object TestAccounts {
    /** Not known to the bank yet. */
    const val NEW = "new@example.com"

    /** One account and its card. */
    const val SIMPLE = "simple@example.com"

    /** Three accounts with cards, and savings that have earned for [MONTHS]. */
    const val SAVER = "saver@example.com"

    /** A loan on schedule, and one repaid before. */
    const val BORROWER = "borrower@example.com"

    /** Two payments missed; the money that is missing is on savings. */
    const val OVERDUE = "overdue@example.com"

    /** The last payment is tomorrow. */
    const val LAST_PAYMENT = "lastpayment@example.com"

    /** The bank would lend less than was asked for, and waits for an answer. */
    const val OFFER = "offer@example.com"

    val ALL = listOf(NEW, SIMPLE, SAVER, BORROWER, OVERDUE, LAST_PAYMENT, OFFER)

    /** Of interest on savings. */
    const val MONTHS = 6L
}

/**
 * Lives through the last months on the real server with a clock of its own, so everything is there as if it had happened:
 * the server itself pays the interest and takes the payments of loans.
 */
internal fun seedTestAccounts(database: DatabaseConfig) {
    database.empty()
    val clock = MovableClock()
    val mails = LastCodeMailer()
    withRates { ratesUrl ->
        val config = ServerConfig.from(
            mapOf(
                "PLAZA_DB_URL" to database.url,
                "PLAZA_DB_USER" to database.user,
                "PLAZA_DB_PASSWORD" to database.password,
                "PLAZA_RATES_URL" to ratesUrl,
            ),
        )
        testApplication {
            application {
                install(Koin) {
                    modules(
                        serverModule,
                        module {
                            single<ServerConfig> { config }
                            single<Clock> { clock }
                            single<Mailer> { mails }
                        },
                    )
                }
                configureServer()
            }
            TestAccountsStory(this, database, clock, mails).tell()
        }
    }
}

private class TestAccountsStory(
    private val server: ApplicationTestBuilder,
    private val database: DatabaseConfig,
    private val clock: MovableClock,
    private val mails: Mailbox,
) {
    private val today = LocalDate.now(bankZone)

    /** What people did, in any order here and by the time in [tell]. */
    private val events = mutableListOf<Event>()

    suspend fun tell() {
        saver()
        borrower()
        overdue()
        lastPayment()
        val history = events.sortedBy { it.at }
        clock.moveTo(history.first().at)
        // Otherwise only the first request would start it, and there would be no tables yet.
        server.startApplication()
        history.forEach { event ->
            goTo(event.at)
            event.happens()
        }
        goTo(Instant.now())
        server.signUp(mails, "Nadia", TestAccounts.NEW)
        val simple = customer("Petro", TestAccounts.SIMPLE)
        simple.issuedCard(simple.opened(MAIN, "UAH"))
        val offered = customer("Ihor", TestAccounts.OFFER)
        offered.issuedCard(offered.opened(MAIN, "UAH"))
        offered.answered(offered.applied(loan(100_000_00, incomeMinor = 12_000_00)))
    }

    private fun saver() {
        val firstMonth = today.withDayOfMonth(1).minusMonths(TestAccounts.MONTHS)
        lateinit var hryvnias: AccountResponse
        lateinit var savings: AccountResponse
        on(firstMonth.withDayOfMonth(SAVING_DAY)) {
            val olena = customer("Olena", TestAccounts.SAVER)
            hryvnias = olena.opened(MAIN, "UAH")
            val euros = olena.opened("Currency account", "EUR")
            val dollars = olena.opened("Travel", "USD")
            olena.issuedCard(hryvnias, "visa")
            olena.issuedCard(euros, "mastercard")
            olena.issuedCard(dollars, "visa")
            olena.move(hryvnias, euros, 15_000_00, RATE)
            olena.move(hryvnias, dollars, 5_000_00, RATE)
            savings = olena.openedSavings("UAH")
            val euroSavings = olena.openedSavings("EUR")
            olena.move(hryvnias, savings, 10_000_00)
            olena.move(euros, euroSavings, 200_00)
        }
        (1..TestAccounts.MONTHS).forEach { month ->
            on(firstMonth.plusMonths(month).withDayOfMonth(SAVING_DAY)) {
                signedIn(TestAccounts.SAVER).move(hryvnias, savings, 1_000_00)
            }
        }
    }

    /** Five of twelve payments are made, the sixth is in some days. */
    private fun borrower() {
        val start = today.minusMonths(5).minusDays(DAYS_SINCE_PAYMENT)
        on(start.minusMonths(3)) {
            val maria = customer("Maria", TestAccounts.BORROWER)
            maria.issuedCard(maria.opened(MAIN, "UAH"))
            maria.borrow(loan(10_000_00, months = 6))
        }
        on(start.minusDays(DAYS_SINCE_PAYMENT)) {
            val maria = signedIn(TestAccounts.BORROWER)
            val first = maria.loans().loans.single()
            maria.repay(first, first.payoffMinor).expect(HttpStatusCode.NoContent)
        }
        on(start) { signedIn(TestAccounts.BORROWER).borrow(loan(60_000_00)) }
    }

    /** Three payments are made. Then the money goes to savings, and two more can't be. */
    private fun overdue() {
        val start = today.minusMonths(5).minusDays(DAYS_SINCE_PAYMENT)
        lateinit var current: AccountResponse
        lateinit var savings: AccountResponse
        on(start) {
            val andrii = customer("Andrii", TestAccounts.OVERDUE)
            current = andrii.opened(MAIN, "UAH")
            andrii.issuedCard(current)
            savings = andrii.openedSavings("UAH")
            andrii.borrow(loan(60_000_00))
        }
        on(start.plusMonths(3).plusDays(DAYS_SINCE_PAYMENT)) {
            val andrii = signedIn(TestAccounts.OVERDUE)
            andrii.move(current, savings, andrii.balance() - TOO_LITTLE)
        }
    }

    private fun lastPayment() = on(today.plusDays(1).minusMonths(YEAR)) {
        val iryna = customer("Iryna", TestAccounts.LAST_PAYMENT)
        iryna.issuedCard(iryna.opened(MAIN, "UAH"))
        iryna.borrow(loan(30_000_00))
    }

    private fun loan(amountMinor: Long, months: Int = YEAR.toInt(), incomeMinor: Long = 60_000_00) =
        LoanApplicationRequest("UAH", amountMinor, months, incomeMinor, LoanEmployments.EMPLOYED)

    /** Nothing happens in the future. */
    private fun on(day: LocalDate, happens: suspend () -> Unit) {
        val at = day.atTime(MORNING).atZone(bankZone).toInstant()
        if (at < Instant.now()) events += Event(at, happens)
    }

    private suspend fun customer(name: String, email: String): Person =
        server.signUp(mails, name, email).also { database.confirmIdentity(it, name) }

    /** The access token of a month ago is over. */
    private suspend fun signedIn(email: String): Person = server.signIn(mails, email)

    /** Stops at every moment when the server has something to do, so each month is paid on its day. */
    private suspend fun goTo(moment: Instant) {
        while (true) {
            val next = database.query(NEXT_DUE).takeIf { it in 1..moment.toEpochMilli() } ?: break
            if (next > clock.millis()) clock.moveTo(Instant.ofEpochMilli(next))
            waitForServer()
        }
        clock.moveTo(moment)
        waitForServer()
    }

    /** Until it has caught up with the clock. */
    private suspend fun waitForServer() = withTimeout(30.seconds) {
        while (database.query("SELECT count(*) FROM ($ALL_DUE) due WHERE at <= ${clock.millis()}") > 0) {
            delay(50.milliseconds)
        }
    }

    private suspend fun Person.move(
        from: AccountResponse,
        to: AccountResponse,
        amountMinor: Long,
        rate: String? = null,
    ) = transfer(OwnTransferRequest(from.id, to.id, amountMinor, rate)).expect(HttpStatusCode.NoContent)

    private class Event(val at: Instant, val happens: suspend () -> Unit)

    private companion object {
        const val MAIN = "Regular account"

        /** As [withRates] says. */
        const val RATE = "0.02"
        const val SAVING_DAY = 5
        const val YEAR = 12L
        const val DAYS_SINCE_PAYMENT = 10L

        /** Less than one payment. */
        const val TOO_LITTLE = 1_500_00L
        val MORNING: LocalTime = LocalTime.of(10, 0)

        const val SAVINGS_DUE = "SELECT interest_due_at AS at FROM accounts_account WHERE closed_at IS NULL"
        const val LOANS_DUE = "SELECT check_at AS at FROM loans_loan"
        const val ALL_DUE = "$SAVINGS_DUE UNION ALL $LOANS_DUE"

        /** Without what is overdue: the server tries that every hour, and nothing new comes of it. */
        const val NEXT_DUE = "SELECT coalesce(min(at), 0) FROM ($SAVINGS_DUE UNION ALL $LOANS_DUE " +
            "WHERE months_charged = (SELECT count(*) FROM loans_payment WHERE loan_id = loans_loan.id)) due"
    }
}

/** Everything in it is deleted, so only a database of this machine that nobody uses right now. */
private fun DatabaseConfig.empty() {
    val host = URI(url.removePrefix("jdbc:")).host
    require(host in setOf("localhost", "127.0.0.1")) { "Only a local database can be emptied, not the one at $host" }
    val others = query(
        "SELECT count(*) FROM pg_stat_activity WHERE datname = current_database() " +
            "AND backend_type = 'client backend' AND pid <> pg_backend_pid()",
    )
    check(others == 0L) { "Something uses the database: stop the server (and psql) first" }
    connect { it.createStatement().use { sql -> sql.execute("DROP SCHEMA public CASCADE; CREATE SCHEMA public") } }
}

private fun DatabaseConfig.query(sql: String): Long = connect { connection ->
    connection.createStatement().use { statement ->
        statement.executeQuery(sql).use { rows ->
            rows.next()
            rows.getLong(1)
        }
    }
}

private fun <T> DatabaseConfig.connect(block: (Connection) -> T): T =
    DriverManager.getConnection(url, user, password).use(block)

/** The code is the first word of the subject. */
private class LastCodeMailer : Mailer, Mailbox {

    @Volatile
    private var last: Mail? = null

    override suspend fun send(mail: Mail) {
        last = mail
    }

    override fun lastCode(): String = checkNotNull(last) { "No mail yet" }.subject.substringBefore(' ')
}
