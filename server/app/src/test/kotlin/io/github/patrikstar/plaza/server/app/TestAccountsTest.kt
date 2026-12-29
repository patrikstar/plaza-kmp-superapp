package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.accounts.contract.AccountKinds
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanPaymentStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoanStatuses
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** The command that fills a developer's database (ADR-055). Needs Docker. */
class TestAccountsTest {

    @Test
    fun everyAccountIsAsTheGuideSays() = withPostgres { postgres ->
        withMailpit { mailpit ->
            val database = DatabaseConfig(postgres.jdbcUrl, postgres.username, postgres.password)
            postgres.execute("CREATE TABLE left_over (id int)")
            seedTestAccounts(database)
            testApplication {
                serverOn(postgres, mailpit)
                val mailbox = Mailbox { mailpit.lastCode() }

                val saver = signIn(mailbox, TestAccounts.SAVER).changes()
                val (savings, current) = saver.accounts.partition { it.kind == AccountKinds.SAVINGS }
                assertEquals(listOf("UAH", "EUR", "USD"), current.map { it.currency })
                assertEquals(listOf("UAH", "EUR"), savings.map { it.currency })
                assertEquals(current.map { it.id }.toSet(), saver.cards.map { it.accountId }.toSet())
                assertTrue(saver.accounts.all { it.balanceMinor > 0 })
                val interest = saver.transactions.filter { it.kind == TransactionKinds.INTEREST }
                assertEquals(
                    savings.map { TestAccounts.MONTHS.toInt() },
                    savings.map { account -> interest.count { it.accountId == account.id } },
                )
                val paidOn = interest.map {
                    Instant.ofEpochMilli(it.occurredAt).atZone(ZoneId.of("Europe/Kyiv")).dayOfMonth
                }
                assertEquals(setOf(1), paidOn.toSet())
                assertTrue(saver.transactions.all { it.occurredAt <= System.currentTimeMillis() })

                val simple = signIn(mailbox, TestAccounts.SIMPLE).changes()
                assertEquals(1 to 1, simple.accounts.size to simple.cards.size)

                loansAreAsTheGuideSays(mailbox)

                val new = signIn(mailbox, TestAccounts.NEW)
                val refused = new.open("Main", "UAH")
                assertEquals(HttpStatusCode.Forbidden, refused.status, refused.bodyAsText())
            }
        }
    }

    private suspend fun ApplicationTestBuilder.loansAreAsTheGuideSays(mailbox: Mailbox) {
        fun LoanResponse.paid() = payments.count { it.status == LoanPaymentStatuses.PAID }

        val (repaid, open) = signIn(mailbox, TestAccounts.BORROWER).loans().loans
        assertEquals(LoanStatuses.REPAID to LoanStatuses.ACTIVE, repaid.status to open.status)
        assertEquals(5 to 12, open.paid() to open.payments.size)
        assertTrue(open.payments.take(5).all { it.paidOn == it.dueOn }, "${open.payments}")

        val late = signIn(mailbox, TestAccounts.OVERDUE)
        val overdue = late.loans().loans.single()
        assertEquals(LoanStatuses.OVERDUE to 3, overdue.status to overdue.paid())
        assertEquals(2, overdue.payments.count { it.status == LoanPaymentStatuses.OVERDUE })
        assertTrue(late.balance() < overdue.payments.first().amountMinor)

        val last = signIn(mailbox, TestAccounts.LAST_PAYMENT)
        val ending = last.loans().loans.single()
        assertEquals(LoanStatuses.ACTIVE to 11, ending.status to ending.paid())
        assertEquals(LocalDate.now(ZoneId.of("Europe/Kyiv")).plusDays(1).toString(), ending.payments.last().dueOn)
        assertTrue(last.balance() > ending.payoffMinor)

        val offered = signIn(mailbox, TestAccounts.OFFER).loans()
        assertEquals(emptyList(), offered.loans)
        assertEquals(LoanApplicationStatuses.OFFERED, offered.applications.single().status)
    }

    @Test
    fun onlyADatabaseOfThisMachineIsEmptied() {
        val remote = DatabaseConfig("jdbc:postgresql://db.example.com:5432/plaza", "plaza", "plaza")

        assertFailsWith<IllegalArgumentException> { seedTestAccounts(remote) }
    }

    @Test
    fun aDatabaseInUseIsLeftAlone() = withPostgres { postgres ->
        postgres.createConnection("").use {
            val database = DatabaseConfig(postgres.jdbcUrl, postgres.username, postgres.password)
            assertFailsWith<IllegalStateException> { seedTestAccounts(database) }
        }
    }
}
