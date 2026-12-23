package io.github.patrikstar.plaza.server.app

import com.sun.net.httpserver.HttpServer
import io.github.patrikstar.plaza.feature.auth.contract.DeleteAccountRequest
import io.github.patrikstar.plaza.feature.banking.contract.AccountResponse
import io.github.patrikstar.plaza.feature.banking.contract.BankingApiErrorCodes
import io.github.patrikstar.plaza.feature.banking.contract.BankingSignal
import io.github.patrikstar.plaza.feature.banking.contract.CardFrozenRequest
import io.github.patrikstar.plaza.feature.banking.contract.CardResponse
import io.github.patrikstar.plaza.feature.banking.contract.ChangesResponse
import io.github.patrikstar.plaza.feature.banking.contract.IssueCardRequest
import io.github.patrikstar.plaza.feature.banking.contract.OpenAccountRequest
import io.github.patrikstar.plaza.feature.banking.contract.PaymentCodeResponse
import io.github.patrikstar.plaza.feature.banking.contract.PaymentRequest
import io.github.patrikstar.plaza.feature.banking.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.banking.contract.PaymentStatuses
import io.github.patrikstar.plaza.feature.banking.contract.RateResponse
import io.github.patrikstar.plaza.feature.banking.contract.RecipientAccountDto
import io.github.patrikstar.plaza.feature.banking.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.banking.contract.TransferRequest
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import io.ktor.websocket.close
import java.net.InetAddress
import java.net.InetSocketAddress
import java.sql.DriverManager
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.testcontainers.containers.GenericContainer
import org.testcontainers.postgresql.PostgreSQLContainer

/** Two people and their money on the real server and PostgreSQL; only the exchange rates are made up. Needs Docker. */
class BankingServerTest {

    @Test
    fun theFirstAccountComesWithAWelcomeBonusOnceAndNoCard() = bank { olena, _ ->
        assertEquals(ChangesResponse(0, emptyList(), emptyList(), emptyList(), emptyList(), false), olena.changes())

        val id = UUID.randomUUID().toString()
        repeat(2) { olena.open("Main", "UAH", id).expect(HttpStatusCode.NoContent) }
        olena.opened("Euro", "EUR")

        val bank = olena.changes()
        assertEquals(listOf("Main" to 50_000_00L, "Euro" to 0L), bank.accounts.map { it.name to it.balanceMinor })
        assertEquals(id, bank.accounts.first().id)
        assertEquals(0, bank.cards.size)
        val bonus = bank.transactions.single()
        assertEquals(TransactionKinds.WELCOME_BONUS to 50_000_00L, bonus.kind to bonus.amountMinor)
        assertEquals(emptyList(), olena.changes(after = bank.version).transactions)
    }

    @Test
    fun anAccountMustBeValidAndTheOnlyOneInItsCurrency() = bank { olena, taras ->
        val first = olena.opened("Main", "UAH")
        for ((name, currency) in listOf(" " to "UAH", "a".repeat(41) to "UAH", "Main" to "GBP")) {
            assertProblem(
                olena.open(name, currency),
                HttpStatusCode.UnprocessableEntity,
                ApiErrorCodes.VALIDATION_FAILED,
            )
        }
        assertProblem(
            olena.open("Main", "EUR", first.id),
            HttpStatusCode.Conflict,
            BankingApiErrorCodes.IDEMPOTENCY_CONFLICT,
        )
        assertProblem(
            taras.open("Main", "UAH", first.id),
            HttpStatusCode.Conflict,
            BankingApiErrorCodes.IDEMPOTENCY_CONFLICT,
        )
        assertEquals(emptyList(), taras.changes().accounts)
        assertProblem(olena.open("Extra", "UAH"), HttpStatusCode.Conflict, BankingApiErrorCodes.CURRENCY_TAKEN)
    }

    @Test
    fun anAccountGetsAsManyCardsAsItsOwnerWants() = bank { olena, _ ->
        val main = olena.opened("Main", "UAH")
        val euro = olena.opened("Euro", "EUR")
        val before = olena.changes().version

        val id = UUID.randomUUID().toString()
        olena.issueCard(IssueCardRequest(euro.id, "mastercard", " Travel ")).expect(HttpStatusCode.NoContent)
        repeat(2) { olena.issueCard(IssueCardRequest(main.id, "visa"), id).expect(HttpStatusCode.NoContent) }
        olena.issueCard(IssueCardRequest(main.id, "mastercard", "Online")).expect(HttpStatusCode.NoContent)

        val bank = olena.changes()
        assertEquals(before + 3, bank.version)
        assertEquals(
            listOf(
                Triple(main.id, "visa", null),
                Triple(main.id, "mastercard", "Online"),
                Triple(euro.id, "mastercard", "Travel"),
            ),
            bank.cards.map { Triple(it.accountId, it.network, it.name) },
        )
        assertEquals(listOf("400099", "555599", "555599"), bank.cards.map { it.number.take(6) })
        assertEquals(setOf("OLENA KOVAL"), bank.cards.map { it.holder }.toSet())
        assertProblem(
            olena.issueCard(IssueCardRequest(main.id, "mastercard"), id),
            HttpStatusCode.Conflict,
            BankingApiErrorCodes.IDEMPOTENCY_CONFLICT,
        )
    }

    @Test
    fun aClosedAccountKeepsOnlyItsHistory() = bank { olena, taras ->
        val main = olena.opened("Main", "UAH")
        val euro = olena.opened("Euro", "EUR")
        val card = olena.issuedCard(euro)
        val his = taras.opened("Main", "UAH")
        assertProblem(olena.close(main), HttpStatusCode.Conflict, BankingApiErrorCodes.NOT_EMPTY)
        assertProblem(taras.close(euro), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)

        val transfer = UUID.randomUUID().toString()
        val there = TransferRequest(main.id, euro.id, 100_00, rate = "0.02")
        olena.transfer(there, transfer).expect(HttpStatusCode.NoContent)
        olena.pay(euro, iban(GERMAN_IBAN), 2_00).expect(HttpStatusCode.NoContent)
        assertProblem(olena.close(euro), HttpStatusCode.Conflict, BankingApiErrorCodes.PAYMENT_PENDING)
        withTimeout(15.seconds) {
            while (olena.changes().transactions.any { it.payment?.status == PaymentStatuses.PENDING }) {
                delay(200.milliseconds)
            }
        }

        val before = olena.changes().version
        repeat(2) { olena.close(euro).expect(HttpStatusCode.NoContent) }

        val bank = olena.changes()
        assertEquals(before + 1, bank.version)
        assertEquals(listOf(false, true), bank.accounts.map { it.closedAt != null })
        assertEquals(2, bank.transactions.count { it.accountId == euro.id })
        // Sent again after a lost answer: it was done.
        olena.transfer(there, transfer).expect(HttpStatusCode.NoContent)
        for (refused in listOf(
            olena.transfer(there),
            olena.issueCard(IssueCardRequest(euro.id, "visa")),
            olena.call(HttpMethod.Put, "$BANKING/cards/${card.id}/frozen", CardFrozenRequest(true)),
        )) {
            assertProblem(refused, HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        }
        for (number in listOf(iban(euro.iban), RecipientAccountDto(RecipientAccountDto.KIND_CARD, card.number))) {
            assertProblem(
                taras.pay(his, number, 1_00),
                HttpStatusCode.UnprocessableEntity,
                BankingApiErrorCodes.RECIPIENT_NOT_FOUND,
            )
        }
    }

    @Test
    fun afterTheLastAccountANewOneOpensWithoutAnotherBonus() = bank { olena, taras ->
        val first = olena.opened("Main", "UAH")
        val his = taras.opened("Main", "UAH")
        repeat(5) { olena.pay(first, iban(his.iban), 9_999_00).expect(HttpStatusCode.NoContent) }
        olena.pay(first, iban(his.iban), 5_00).expect(HttpStatusCode.NoContent)
        olena.close(first).expect(HttpStatusCode.NoContent)

        val second = olena.opened("Again", "UAH")

        assertNotEquals(first.iban, second.iban)
        assertEquals(0, second.balanceMinor)
        assertEquals(1, olena.changes().transactions.count { it.kind == TransactionKinds.WELCOME_BONUS })
    }

    @Test
    fun aCardMustBeValidAndForAnAccountOfOnesOwn() = bank { olena, taras ->
        val hers = olena.opened("Main", "UAH")
        val his = taras.opened("Main", "UAH")
        for (request in listOf(IssueCardRequest(hers.id, "amex"), IssueCardRequest(hers.id, "visa", "a".repeat(21)))) {
            assertProblem(
                olena.issueCard(request),
                HttpStatusCode.UnprocessableEntity,
                ApiErrorCodes.VALIDATION_FAILED,
            )
        }
        assertProblem(
            taras.issueCard(IssueCardRequest(hers.id, "visa")),
            HttpStatusCode.NotFound,
            ApiErrorCodes.NOT_FOUND,
        )
        val card = olena.issuedCard(hers)
        assertProblem(
            taras.issueCard(IssueCardRequest(his.id, "visa"), card.id),
            HttpStatusCode.Conflict,
            BankingApiErrorCodes.IDEMPOTENCY_CONFLICT,
        )
        assertEquals(0, taras.changes().cards.size)
    }

    @Test
    fun aTransferConvertsAtTheRateTheUserSaw() = bank { olena, _ ->
        val hryvnia = olena.opened("Main", "UAH")
        val euro = olena.opened("Euro", "EUR")
        val rate = olena.call(HttpMethod.Get, "$BANKING/rate?from=UAH&to=EUR").read<RateResponse>().rate
        assertEquals("0.02", rate)
        // Frankfurter knows no such rate here: no guess instead.
        assertProblem(
            olena.call(HttpMethod.Get, "$BANKING/rate?from=UAH&to=USD"),
            HttpStatusCode.ServiceUnavailable,
            ApiErrorCodes.SERVER_UNAVAILABLE,
        )

        val id = UUID.randomUUID().toString()
        val request = TransferRequest(hryvnia.id, euro.id, 1_000_00, rate)
        repeat(2) { olena.transfer(request, id).expect(HttpStatusCode.NoContent) }

        assertEquals(listOf(49_000_00L, 20_00L), olena.changes().accounts.map { it.balanceMinor })
        val lines = olena.changes().transactions.drop(1)
        assertEquals(
            listOf(TransactionKinds.TRANSFER_OUT to "Euro", TransactionKinds.TRANSFER_IN to "Main"),
            lines.map { it.kind to it.title },
        )
        val refused = listOf(
            olena.transfer(request.copy(amountMinor = 5), id) to BankingApiErrorCodes.IDEMPOTENCY_CONFLICT,
            olena.transfer(request.copy(rate = "0.03")) to BankingApiErrorCodes.RATE_CHANGED,
            olena.transfer(request.copy(amountMinor = 49_000_01)) to BankingApiErrorCodes.INSUFFICIENT_FUNDS,
        )
        refused.forEach { (answer, code) -> assertProblem(answer, HttpStatusCode.Conflict, code) }
        assertProblem(
            olena.transfer(request.copy(amountMinor = 1)),
            HttpStatusCode.UnprocessableEntity,
            BankingApiErrorCodes.AMOUNT_TOO_SMALL,
        )
        assertProblem(
            olena.transfer(TransferRequest(euro.id, euro.id, 1)),
            HttpStatusCode.UnprocessableEntity,
            BankingApiErrorCodes.SAME_ACCOUNT,
        )
    }

    @Test
    fun paymentsAtOnceCannotSpendTheSameMoney() = bank { olena, taras ->
        val from = olena.opened("Main", "UAH")
        val to = taras.opened("Main", "UAH")

        val statuses = coroutineScope {
            List(10) { async { olena.pay(from, iban(to.iban), 9_000_00).status } }.awaitAll()
        }

        assertEquals(5, statuses.count { it == HttpStatusCode.NoContent })
        assertEquals(5, statuses.count { it == HttpStatusCode.Conflict })
        assertEquals(5_000_00, olena.changes().accounts.single().balanceMinor)
        assertEquals(95_000_00, taras.changes().accounts.single().balanceMinor)
    }

    @Test
    fun twoPeopleCanPayEachOtherAtOnce() = bank { olena, taras ->
        val hers = olena.opened("Main", "UAH")
        val his = taras.opened("Main", "UAH")

        coroutineScope {
            List(20) {
                async {
                    if (it % 2 ==
                        0
                    ) {
                        olena.pay(hers, iban(his.iban), 1_00)
                    } else {
                        taras.pay(his, iban(hers.iban), 1_00)
                    }
                }
            }.awaitAll().forEach { it.expect(HttpStatusCode.NoContent) }
        }

        for (person in listOf(olena, taras)) {
            val bank = person.changes()
            assertEquals(50_000_00, bank.accounts.single().balanceMinor)
            assertEquals((1L..21L).toList(), bank.transactions.map { it.version })
        }
    }

    @Test
    fun moneyToAnotherPersonArrivesAtOnceAndIsSignalled() = bank { olena, taras ->
        val from = olena.opened("Main", "UAH")
        // A Mastercard: every network of the bank is known as its own.
        val card = taras.issuedCard(taras.opened("Main", "UAH"), "mastercard")
        val live = taras.connect()
        live.nextText() // Connected.

        val id = UUID.randomUUID().toString()
        repeat(2) {
            olena.pay(from, RecipientAccountDto(RecipientAccountDto.KIND_CARD, card.number), 100_00, id = id)
                .expect(HttpStatusCode.NoContent)
        }

        assertEquals(BankingSignal.CHANGED, live.nextText())
        live.close()
        val received = taras.changes().transactions.last()
        assertEquals(TransactionKinds.PAYMENT_IN to "Olena Koval", received.kind to received.title)
        assertEquals(100_00L to null, received.amountMinor to received.payment)
        val bank = olena.changes()
        assertEquals(49_900_00, bank.accounts.single().balanceMinor)
        assertEquals(PaymentStatuses.COMPLETED, bank.transactions.last().payment?.status)
        assertEquals("Friend" to card.number, bank.recipients.single().let { it.name to it.account.value })
    }

    @Test
    fun aRecipientMustExistAndTakeTheCurrency() = bank { olena, taras ->
        val from = olena.opened("Main", "UAH")
        val euro = taras.opened("Euro", "EUR")

        val refused = listOf(
            olena.pay(from, iban(euro.iban), 1_00) to BankingApiErrorCodes.RECIPIENT_CURRENCY,
            olena.pay(from, iban(GERMAN_IBAN), 1_00) to BankingApiErrorCodes.RECIPIENT_CURRENCY,
            olena.pay(from, iban(UNUSED_PLAZA_IBAN), 1_00) to BankingApiErrorCodes.RECIPIENT_NOT_FOUND,
            olena.pay(from, iban(from.iban), 1_00) to BankingApiErrorCodes.SAME_ACCOUNT,
            olena.pay(from, iban(euro.iban.dropLast(1)), 1_00) to ApiErrorCodes.VALIDATION_FAILED,
            olena.pay(from, iban(UKRAINIAN_IBAN), -1) to ApiErrorCodes.VALIDATION_FAILED,
        )
        refused.forEach { (answer, code) -> assertProblem(answer, HttpStatusCode.UnprocessableEntity, code) }
        assertEquals(1, olena.changes().transactions.size)
    }

    @Test
    fun anotherBankAnswersLaterAndAClosedAccountGivesTheMoneyBack() = bank { olena, _ ->
        val from = olena.opened("Main", "UAH")
        olena.pay(from, iban(UKRAINIAN_IBAN), 100_00).expect(HttpStatusCode.NoContent)
        val closed = RecipientAccountDto(RecipientAccountDto.KIND_CARD, CLOSED_CARD)
        olena.pay(from, closed, 200_00).expect(HttpStatusCode.NoContent)

        val sent = olena.changes()
        assertEquals(listOf("pending", "pending"), sent.transactions.drop(1).map { it.payment?.status })
        assertEquals(49_700_00, sent.accounts.single().balanceMinor)

        val settled = withTimeout(15.seconds) {
            var changes = olena.changes(after = sent.version)
            while (changes.transactions.size < 3) {
                delay(200.milliseconds)
                changes = olena.changes(after = sent.version)
            }
            changes
        }
        val refund = settled.transactions.single { it.kind == TransactionKinds.REFUND }
        assertEquals(200_00L to PaymentStatuses.REJECTED, refund.amountMinor to refund.payment?.status)
        assertEquals(PaymentResponse.REJECTION_ACCOUNT_CLOSED, refund.payment?.rejection)
        assertEquals(
            listOf(PaymentStatuses.COMPLETED, PaymentStatuses.REJECTED),
            settled.transactions.filter { it.kind == TransactionKinds.PAYMENT_OUT }
                .sortedByDescending { it.amountMinor }
                .map { it.payment?.status },
        )
        assertEquals(49_900_00, settled.accounts.single().balanceMinor)
    }

    @Test
    fun aLargePaymentNeedsTheCodeFromTheEmail() = bankWithMail { olena, mailpit ->
        val from = olena.opened("Main", "UAH")
        val to = iban(UKRAINIAN_IBAN)
        val id = UUID.randomUUID().toString()
        assertProblem(
            olena.pay(from, to, LARGE, id = id),
            HttpStatusCode.UnprocessableEntity,
            BankingApiErrorCodes.CODE_REQUIRED,
        )
        assertEquals(6, olena.requestCode(from, to, LARGE, id).codeLength)
        val code = mailpit.lastCode()

        val refused = listOf(
            olena.pay(from, to, LARGE, id = id, code = wrong(code)) to BankingApiErrorCodes.CODE_INVALID,
            olena.pay(from, to, LARGE + 1, id = id, code = code) to BankingApiErrorCodes.CODE_EXPIRED,
        )
        refused.forEach { (answer, problem) ->
            assertProblem(answer, HttpStatusCode.UnprocessableEntity, problem)
        }
        repeat(2) { olena.pay(from, to, LARGE, id = id, code = code).expect(HttpStatusCode.NoContent) }
        assertEquals(50_000_00 - LARGE, olena.changes().accounts.single().balanceMinor)
    }

    @Test
    fun aCodeEndsAfterThreeWrongTries() = bankWithMail { olena, mailpit ->
        val from = olena.opened("Main", "UAH")
        val to = iban(UKRAINIAN_IBAN)
        val id = UUID.randomUUID().toString()
        olena.requestCode(from, to, LARGE, id)
        val code = mailpit.lastCode()

        val codes = List(3) { wrong(code) } + code
        val answers = codes.map { olena.pay(from, to, LARGE, id = id, code = it) }

        val expected = List(2) { BankingApiErrorCodes.CODE_INVALID } + List(2) { BankingApiErrorCodes.CODE_EXPIRED }
        answers.zip(expected).forEach { (answer, problem) ->
            assertProblem(answer, HttpStatusCode.UnprocessableEntity, problem)
        }
        olena.requestCode(from, to, LARGE, id)
        olena.pay(from, to, LARGE, id = id, code = mailpit.lastCode()).expect(HttpStatusCode.NoContent)
    }

    @Test
    fun aStrangersMoneyIsOutOfReach() = bank { olena, taras ->
        val hers = olena.opened("Main", "UAH")
        val his = taras.opened("Main", "UAH")
        val card = olena.issuedCard(hers)

        val attempts = listOf(
            taras.pay(hers, iban(his.iban), 1_00),
            taras.transfer(TransferRequest(hers.id, his.id, 1_00)),
            taras.call(HttpMethod.Put, "$BANKING/cards/${card.id}/frozen", CardFrozenRequest(true)),
        )
        attempts.forEach { assertProblem(it, HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND) }

        olena.call(HttpMethod.Put, "$BANKING/cards/${card.id}/frozen", CardFrozenRequest(true))
            .expect(HttpStatusCode.NoContent)
        val bank = olena.changes()
        assertEquals(false to true, card.isFrozen to bank.cards.single().isFrozen)
        assertEquals(50_000_00, bank.accounts.single().balanceMinor)
    }

    @Test
    fun deletingTheUserDeletesTheirBankButNotWhatOthersReceived() = bank { olena, taras ->
        val from = olena.opened("Main", "UAH")
        val to = taras.opened("Main", "UAH")
        olena.pay(from, iban(to.iban), 100_00).expect(HttpStatusCode.NoContent)

        olena.call(HttpMethod.Post, "/v1/profile/delete", DeleteAccountRequest(Person.PASSWORD))
            .expect(HttpStatusCode.NoContent)

        assertEquals(50_100_00, taras.changes().accounts.single().balanceMinor)
        assertProblem(
            taras.pay(to, iban(from.iban), 1_00),
            HttpStatusCode.UnprocessableEntity,
            BankingApiErrorCodes.RECIPIENT_NOT_FOUND,
        )
    }

    private suspend fun Person.changes(after: Long = 0): ChangesResponse =
        call(HttpMethod.Get, "$BANKING/changes?after=$after").read()

    private suspend fun Person.open(
        name: String,
        currency: String,
        id: String = UUID.randomUUID().toString(),
    ): HttpResponse = call(HttpMethod.Put, "$BANKING/accounts/$id", OpenAccountRequest(name, currency))

    private suspend fun Person.opened(name: String, currency: String): AccountResponse {
        open(name, currency).expect(HttpStatusCode.NoContent)
        return changes().accounts.last()
    }

    private suspend fun Person.close(account: AccountResponse): HttpResponse =
        call(HttpMethod.Put, "$BANKING/accounts/${account.id}/closed")

    private suspend fun Person.issueCard(
        request: IssueCardRequest,
        id: String = UUID.randomUUID().toString(),
    ): HttpResponse = call(HttpMethod.Put, "$BANKING/cards/$id", request)

    /** The first card of the [account]. */
    private suspend fun Person.issuedCard(account: AccountResponse, network: String = "visa"): CardResponse {
        issueCard(IssueCardRequest(account.id, network)).expect(HttpStatusCode.NoContent)
        return changes().cards.single { it.accountId == account.id }
    }

    private suspend fun Person.transfer(
        request: TransferRequest,
        id: String = UUID.randomUUID().toString(),
    ): HttpResponse = call(HttpMethod.Put, "$BANKING/transfers/$id", request)

    private suspend fun Person.pay(
        from: AccountResponse,
        to: RecipientAccountDto,
        amountMinor: Long,
        id: String = UUID.randomUUID().toString(),
        code: String? = null,
    ): HttpResponse = call(HttpMethod.Put, "$BANKING/payments/$id", payment(from, to, amountMinor, code))

    private suspend fun Person.requestCode(
        from: AccountResponse,
        to: RecipientAccountDto,
        amountMinor: Long,
        id: String,
    ): PaymentCodeResponse =
        call(HttpMethod.Post, "$BANKING/payments/$id/code", payment(from, to, amountMinor, code = null)).read()

    private fun payment(from: AccountResponse, to: RecipientAccountDto, amountMinor: Long, code: String?) =
        PaymentRequest(from.id, "Friend", to, amountMinor, saveRecipient = true, code = code)

    private fun wrong(code: String): String = if (code == "000000") "000001" else "000000"

    private fun iban(value: String) = RecipientAccountDto(RecipientAccountDto.KIND_IBAN, value)

    private fun bank(test: suspend (olena: Person, taras: Person) -> Unit) = withServer { olena, _, postgres ->
        test(olena, olena.signUp("Taras").also { postgres.confirmIdentity(it, "Taras") })
    }

    private fun bankWithMail(test: suspend (olena: Person, mailpit: GenericContainer<*>) -> Unit) =
        withServer { olena, mailpit, _ -> test(olena, mailpit) }

    private fun withServer(
        test: suspend (olena: Person, mailpit: GenericContainer<*>, postgres: PostgreSQLContainer) -> Unit,
    ) =
        withPostgres { postgres ->
            withMailpit { mailpit ->
                withRates { ratesUrl ->
                    testApplication {
                        serverOn(postgres, mailpit, ratesUrl)
                        val olena = signUp(mailpit, "Olena").also { postgres.confirmIdentity(it, "Olena") }
                        test(olena, mailpit, postgres)
                    }
                }
            }
        }

    /** As after a passed check, which takes a while and is tested in [KycServerTest]. */
    private fun PostgreSQLContainer.confirmIdentity(person: Person, firstName: String) {
        DriverManager.getConnection(jdbcUrl, username, password).use { connection ->
            val sql = "INSERT INTO kyc_application (user_id, id, status, first_name, last_name) " +
                "VALUES (?::uuid, gen_random_uuid(), 'approved', ?, 'Koval')"
            connection.prepareStatement(sql).use { statement ->
                statement.setString(1, person.id)
                statement.setString(2, firstName)
                statement.executeUpdate()
            }
        }
    }

    /** Answers like Frankfurter: a hryvnia is always two cents. */
    private fun withRates(test: (url: String) -> Unit) {
        val rates = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        rates.createContext("/v2/rates") { exchange ->
            val body = """[{"date":"2026-12-22","base":"UAH","quote":"EUR","rate":0.02}]""".toByteArray()
            exchange.sendResponseHeaders(HttpStatusCode.OK.value, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        rates.start()
        try {
            test("http://localhost:${rates.address.port}")
        } finally {
            rates.stop(0)
        }
    }

    private companion object {
        const val BANKING = "/v1/banking"

        /** From this amount on a payment needs a code. */
        const val LARGE = 10_000_00L
        const val UKRAINIAN_IBAN = "UA213223130000026007233566001"
        const val GERMAN_IBAN = "DE89370400440532013000"
        const val UNUSED_PLAZA_IBAN = "UA869999990000000000000000000"

        /** Another bank's card; four zeros at the end mean that its account is closed. */
        const val CLOSED_CARD = "4111111000030000"
    }
}
