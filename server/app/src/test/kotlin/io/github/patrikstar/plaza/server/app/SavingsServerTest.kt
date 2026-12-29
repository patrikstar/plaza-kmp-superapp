package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.accounts.contract.AccountKinds
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsApiErrorCodes
import io.github.patrikstar.plaza.feature.accounts.contract.BalanceChange
import io.github.patrikstar.plaza.feature.accounts.contract.IssueCardRequest
import io.github.patrikstar.plaza.feature.accounts.contract.OpenAccountRequest
import io.github.patrikstar.plaza.feature.accounts.contract.SavingsInterest
import io.github.patrikstar.plaza.feature.accounts.contract.SavingsRateResponse
import io.github.patrikstar.plaza.feature.accounts.contract.SavingsRatesResponse
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionResponse
import io.github.patrikstar.plaza.feature.transfers.contract.OwnTransferRequest
import io.github.patrikstar.plaza.feature.transfers.contract.TransfersApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.toKotlinLocalDate

/** Savings on the real server and PostgreSQL (ADR-055). Needs Docker. */
class SavingsServerTest {

    @Test
    fun savingsAreOpenedNextToTheCurrentAccount() = bank { olena, _ ->
        assertEquals(
            listOf(
                SavingsRateResponse("UAH", 10_00),
                SavingsRateResponse("EUR", 2_00),
                SavingsRateResponse("USD", 3_00),
            ),
            olena.call(HttpMethod.Get, "$ACCOUNTS/savings/rates").read<SavingsRatesResponse>().rates,
        )
        val refused = olena.openSavings("UAH")
        assertProblem(refused, HttpStatusCode.Conflict, AccountsApiErrorCodes.CURRENT_REQUIRED)
        val main = olena.opened("Main", "UAH")

        val id = UUID.randomUUID().toString()
        repeat(2) { olena.openSavings("UAH", id).expect(HttpStatusCode.NoContent) }

        val savings = olena.changes().accounts.last()
        assertEquals(id to AccountKinds.SAVINGS, savings.id to savings.kind)
        assertEquals(0L to 10_00, savings.balanceMinor to savings.rateBasisPoints)
        assertEquals(null, olena.changes().accounts.first().rateBasisPoints)
        assertProblem(olena.openSavings("UAH"), HttpStatusCode.Conflict, AccountsApiErrorCodes.CURRENCY_TAKEN)
        assertProblem(olena.open("Main", "UAH"), HttpStatusCode.Conflict, AccountsApiErrorCodes.CURRENCY_TAKEN)
        assertProblem(
            olena.open("Savings", "UAH", id),
            HttpStatusCode.Conflict,
            AccountsApiErrorCodes.IDEMPOTENCY_CONFLICT,
        )
        val loan = OpenAccountRequest("Loan", "EUR", kind = "loan")
        assertEquals(
            mapOf("kind" to ValidationCodes.INVALID_FORMAT),
            olena.call(HttpMethod.Put, "$ACCOUNTS/${UUID.randomUUID()}", loan).fieldErrors(),
        )
        assertEquals(listOf(main.id, id), olena.changes().accounts.map { it.id })
    }

    @Test
    fun onlyTheirOwnerMovesMoneyThereAndBack() = bank { olena, taras ->
        val main = olena.opened("Main", "UAH")
        val savings = olena.openedSavings("UAH")
        val his = taras.opened("Main", "UAH")
        olena.transfer(OwnTransferRequest(main.id, savings.id, 1_000_00)).expect(HttpStatusCode.NoContent)
        olena.transfer(OwnTransferRequest(savings.id, main.id, 200_00)).expect(HttpStatusCode.NoContent)
        assertEquals(listOf(49_200_00L, 800_00L), olena.changes().accounts.map { it.balanceMinor })

        assertProblem(olena.pay(savings, person(taras), 1_00), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        assertProblem(
            olena.issueCard(IssueCardRequest(savings.id, "visa")),
            HttpStatusCode.NotFound,
            ApiErrorCodes.NOT_FOUND,
        )
        assertProblem(
            taras.pay(his, iban(savings.iban), 1_00),
            HttpStatusCode.UnprocessableEntity,
            TransfersApiErrorCodes.RECIPIENT_NOT_FOUND,
        )
        // Money for a person never lands on savings.
        taras.pay(his, person(olena), 5_00).expect(HttpStatusCode.NoContent)
        assertEquals(listOf(49_205_00L, 800_00L), olena.changes().accounts.map { it.balanceMinor })
        assertEquals(listOf("UAH"), taras.canReceive(olena))
    }

    /** The server was away for two months: each is paid, and neither twice. */
    @Test
    fun everyMonthThatIsOverIsPaidOnce() = bankWithDatabase { olena, _, postgres ->
        val main = olena.opened("Main", "UAH")
        val savings = olena.openedSavings("UAH")
        olena.transfer(OwnTransferRequest(main.id, savings.id, 36_500_00)).expect(HttpStatusCode.NoContent)
        val thisMonth = LocalDate.now(kyiv).withDayOfMonth(1)
        val twoMonthsAgo = thisMonth.minusMonths(2)
        postgres.execute("UPDATE accounts_transaction SET occurred_at = ${twoMonthsAgo.millis()}")
        postgres.execute(
            "UPDATE accounts_account SET interest_due_at = ${twoMonthsAgo.plusMonths(1).millis()} " +
                "WHERE kind = 'savings'",
        )

        val paid = olena.interest(count = 2)

        // 10 a day.
        val days = listOf(twoMonthsAgo, twoMonthsAgo.plusMonths(1)).map { it.lengthOfMonth() }
        assertEquals(days.map { it * 10_00L }, paid.map { it.amountMinor })
        assertEquals(setOf(savings.id to "Plaza Bank"), paid.map { it.accountId to it.title }.toSet())
        delay(3.seconds)
        assertEquals(36_500_00L + days.sum() * 10_00, olena.changes().accounts.last().balanceMinor)
    }

    @Test
    fun closingSendsTheMoneyAndItsInterestToTheCurrentAccount() = bankWithDatabase { olena, _, postgres ->
        val main = olena.opened("Main", "UAH")
        val savings = olena.openedSavings("UAH")
        olena.transfer(OwnTransferRequest(main.id, savings.id, 50_000_00)).expect(HttpStatusCode.NoContent)
        assertProblem(olena.close(main), HttpStatusCode.Conflict, AccountsApiErrorCodes.SAVINGS_OPEN)
        // There since the month began. On its first day nothing is earned yet.
        val firstDay = LocalDate.now(kyiv).withDayOfMonth(1)
        postgres.execute("UPDATE accounts_transaction SET occurred_at = ${firstDay.millis()}")
        val earned = SavingsInterest.earnedMinor(
            changes = listOf(BalanceChange(firstDay.toKotlinLocalDate(), 50_000_00)),
            rateBasisPoints = 10_00,
            from = firstDay.toKotlinLocalDate(),
            until = LocalDate.now(kyiv).toKotlinLocalDate(),
        )
        olena.close(savings).expect(HttpStatusCode.NoContent)

        val bank = olena.changes()
        assertEquals(listOf(50_000_00L + earned, 0L), bank.accounts.map { it.balanceMinor })
        assertEquals(listOf(false, true), bank.accounts.map { it.closedAt != null })
        olena.close(savings).expect(HttpStatusCode.NoContent)
        assertEquals(bank, olena.changes())
        olena.openedSavings("UAH")
    }
}

private val kyiv = ZoneId.of("Europe/Kyiv")

private fun LocalDate.millis(): Long = atStartOfDay(kyiv).toInstant().toEpochMilli()

/** Waits until savings have been paid [count] times. */
private suspend fun Person.interest(count: Int): List<TransactionResponse> = withTimeout(10.seconds) {
    var found = emptyList<TransactionResponse>()
    while (found.size < count) {
        delay(50.milliseconds)
        found = changes().transactions.filter { it.kind == TransactionKinds.INTEREST }
    }
    found
}
