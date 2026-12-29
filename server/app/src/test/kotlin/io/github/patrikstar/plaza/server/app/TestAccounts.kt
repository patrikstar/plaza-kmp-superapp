package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.accounts.contract.AccountResponse
import io.github.patrikstar.plaza.feature.accounts.contract.SavingsInterest
import io.github.patrikstar.plaza.feature.transfers.contract.OwnTransferRequest
import io.github.patrikstar.plaza.server.common.Mail
import io.github.patrikstar.plaza.server.common.Mailer
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.install
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.net.URI
import java.sql.Connection
import java.sql.DriverManager
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.toJavaZoneId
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

    val ALL = listOf(NEW, SIMPLE, SAVER)
    const val MONTHS = 6L
}

/**
 * Lives through the last months on the real server with a clock of its own, so everything is there as if it had happened:
 * the server itself pays the interest.
 */
internal fun seedTestAccounts(database: DatabaseConfig) {
    database.empty()
    val clock = MovableClock(startOfHistory())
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
    suspend fun tell() {
        saver()
        clock.moveTo(Instant.now())
        server.signUp(mails, "Nadia", TestAccounts.NEW)
        val simple = server.signUp(mails, "Petro", TestAccounts.SIMPLE).also { database.confirmIdentity(it, "Petro") }
        simple.issuedCard(simple.opened("Regular account", "UAH"))
    }

    private suspend fun saver() {
        val olena = server.signUp(mails, "Olena", TestAccounts.SAVER).also { database.confirmIdentity(it, "Olena") }
        val hryvnias = olena.opened("Regular account", "UAH")
        val euros = olena.opened("Currency account", "EUR")
        val dollars = olena.opened("Travel", "USD")
        olena.issuedCard(hryvnias, "visa")
        olena.issuedCard(euros, "mastercard")
        olena.issuedCard(dollars, "visa")
        olena.move(hryvnias, euros, 15_000_00, RATE)
        olena.move(hryvnias, dollars, 5_000_00, RATE)
        val savings = olena.openedSavings("UAH")
        val euroSavings = olena.openedSavings("EUR")
        olena.move(hryvnias, savings, 10_000_00)
        olena.move(euros, euroSavings, 200_00)

        repeat(TestAccounts.MONTHS.toInt()) {
            val monthBegins = clock.instant().atZone(bankZone).toLocalDate().withDayOfMonth(1).plusMonths(1)
            clock.moveTo(monthBegins.atStartOfDay(bankZone).toInstant())
            interestIsPaid()
            val savingDay = monthBegins.withDayOfMonth(SAVING_DAY).atTime(MORNING).atZone(bankZone).toInstant()
            if (savingDay < Instant.now()) {
                clock.moveTo(savingDay)
                // The access token of a month ago is over.
                server.signIn(mails, TestAccounts.SAVER).move(hryvnias, savings, 1_000_00)
            }
        }
    }

    private suspend fun Person.move(
        from: AccountResponse,
        to: AccountResponse,
        amountMinor: Long,
        rate: String? = null,
    ) = transfer(OwnTransferRequest(from.id, to.id, amountMinor, rate)).expect(HttpStatusCode.NoContent)

    /** Until the server has caught up with the clock. */
    private suspend fun interestIsPaid() = withTimeout(30.seconds) {
        while (database.query("$DUE_SAVINGS ${clock.millis()}") > 0) delay(50.milliseconds)
    }

    private companion object {
        /** As [withRates] says. */
        const val RATE = "0.02"
        const val DUE_SAVINGS = "SELECT count(*) FROM accounts_account WHERE closed_at IS NULL AND interest_due_at <="
    }
}

private const val SAVING_DAY = 5
private val MORNING = LocalTime.of(10, 0)

private fun startOfHistory(): Instant = LocalDate.now(bankZone)
    .withDayOfMonth(1)
    .minusMonths(TestAccounts.MONTHS)
    .withDayOfMonth(SAVING_DAY)
    .atTime(MORNING)
    .atZone(bankZone)
    .toInstant()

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

/** Goes on from wherever it is moved to: what happens later must also have a later time. */
private class MovableClock(moment: Instant) : Clock() {

    @Volatile
    private var ahead: Duration = Duration.between(Instant.now(), moment)

    fun moveTo(moment: Instant) {
        ahead = Duration.between(Instant.now(), moment)
    }

    override fun instant(): Instant = Instant.now() + ahead

    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = offset(system(zone), ahead)
}

/** The code is the first word of the subject. */
private class LastCodeMailer : Mailer, Mailbox {

    @Volatile
    private var last: Mail? = null

    override suspend fun send(mail: Mail) {
        last = mail
    }

    override fun lastCode(): String = checkNotNull(last) { "No mail yet" }.subject.substringBefore(' ')
}

private val bankZone: ZoneId = SavingsInterest.TIME_ZONE.toJavaZoneId()
