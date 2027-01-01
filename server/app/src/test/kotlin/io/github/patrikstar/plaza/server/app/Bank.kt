package io.github.patrikstar.plaza.server.app

import com.sun.net.httpserver.HttpServer
import io.github.patrikstar.plaza.feature.accounts.contract.AccountChangesResponse
import io.github.patrikstar.plaza.feature.accounts.contract.AccountKinds
import io.github.patrikstar.plaza.feature.accounts.contract.AccountResponse
import io.github.patrikstar.plaza.feature.accounts.contract.CardResponse
import io.github.patrikstar.plaza.feature.accounts.contract.IssueCardRequest
import io.github.patrikstar.plaza.feature.accounts.contract.OpenAccountRequest
import io.github.patrikstar.plaza.feature.chat.contract.ChangesResponse
import io.github.patrikstar.plaza.feature.chat.contract.ConversationsResponse
import io.github.patrikstar.plaza.feature.chat.contract.MessageResponse
import io.github.patrikstar.plaza.feature.transfers.contract.MoneyRequest
import io.github.patrikstar.plaza.feature.transfers.contract.OwnTransferRequest
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentCodeResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentRequest
import io.github.patrikstar.plaza.feature.transfers.contract.PersonResponse
import io.github.patrikstar.plaza.feature.transfers.contract.RecipientAccountDto
import io.github.patrikstar.plaza.feature.transfers.contract.TransferChangesResponse
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import io.ktor.websocket.close
import java.net.InetAddress
import java.net.InetSocketAddress
import java.sql.DriverManager
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.testcontainers.containers.GenericContainer
import org.testcontainers.postgresql.PostgreSQLContainer

internal suspend fun Person.changes(after: Long = 0): AccountChangesResponse =
    call(HttpMethod.Get, "$ACCOUNTS/changes?after=$after").read()

internal suspend fun Person.transfers(after: Long = 0): TransferChangesResponse =
    call(HttpMethod.Get, "$TRANSFERS/changes?after=$after").read()

internal suspend fun Person.open(
    name: String,
    currency: String,
    id: String = UUID.randomUUID().toString(),
): HttpResponse = call(HttpMethod.Put, "$ACCOUNTS/$id", OpenAccountRequest(name, currency))

internal suspend fun Person.openSavings(currency: String, id: String = UUID.randomUUID().toString()): HttpResponse =
    call(HttpMethod.Put, "$ACCOUNTS/$id", OpenAccountRequest("Savings", currency, AccountKinds.SAVINGS))

internal suspend fun Person.openedSavings(currency: String): AccountResponse {
    openSavings(currency).expect(HttpStatusCode.NoContent)
    return changes().accounts.last()
}

internal suspend fun Person.opened(name: String, currency: String): AccountResponse {
    open(name, currency).expect(HttpStatusCode.NoContent)
    return changes().accounts.last()
}

internal suspend fun Person.close(account: AccountResponse): HttpResponse =
    call(HttpMethod.Put, "$ACCOUNTS/${account.id}/closed")

internal suspend fun Person.issueCard(
    request: IssueCardRequest,
    id: String = UUID.randomUUID().toString(),
): HttpResponse = call(HttpMethod.Put, "$ACCOUNTS/cards/$id", request)

/** The first card of the [account]. */
internal suspend fun Person.issuedCard(account: AccountResponse, network: String = "visa"): CardResponse {
    issueCard(IssueCardRequest(account.id, network)).expect(HttpStatusCode.NoContent)
    return changes().cards.single { it.accountId == account.id }
}

internal suspend fun Person.close(card: CardResponse): HttpResponse =
    call(HttpMethod.Put, "$ACCOUNTS/cards/${card.id}/closed")

internal suspend fun Person.transfer(
    request: OwnTransferRequest,
    id: String = UUID.randomUUID().toString(),
): HttpResponse = call(HttpMethod.Put, "$TRANSFERS/own/$id", request)

internal suspend fun Person.pay(
    from: AccountResponse,
    to: RecipientAccountDto,
    amountMinor: Long,
    id: String = UUID.randomUUID().toString(),
    code: String? = null,
    requestId: String? = null,
    heldFor: String? = null,
    heldTerms: String? = null,
): HttpResponse = call(
    HttpMethod.Put,
    "$TRANSFERS/payments/$id",
    payment(from, to, amountMinor, code, requestId, heldFor, heldTerms),
)

internal suspend fun Person.requestCode(
    from: AccountResponse,
    to: RecipientAccountDto,
    amountMinor: Long,
    id: String,
): PaymentCodeResponse = tryRequestCode(from, to, amountMinor, id).read()

internal suspend fun Person.tryRequestCode(
    from: AccountResponse,
    to: RecipientAccountDto,
    amountMinor: Long,
    id: String,
    heldFor: String? = null,
): HttpResponse =
    call(HttpMethod.Post, "$TRANSFERS/payments/$id/code", payment(from, to, amountMinor, null, heldFor = heldFor))

private fun payment(
    from: AccountResponse,
    to: RecipientAccountDto,
    amountMinor: Long,
    code: String?,
    requestId: String? = null,
    heldFor: String? = null,
    heldTerms: String? = null,
) = PaymentRequest(
    fromAccountId = from.id,
    recipientName = "Friend",
    recipient = to,
    amountMinor = amountMinor,
    saveRecipient = true,
    requestId = requestId,
    heldFor = heldFor,
    heldTerms = heldTerms,
    code = code,
)

/** The currencies [other] can receive. */
internal suspend fun Person.canReceive(other: Person): List<String> =
    call(HttpMethod.Get, "$TRANSFERS/people/${other.id}").read<PersonResponse>().currencies

internal suspend fun Person.ask(
    payer: Person,
    amountMinor: Long,
    currency: String = "UAH",
    id: String = UUID.randomUUID().toString(),
): HttpResponse = call(HttpMethod.Put, "$TRANSFERS/requests/$id", MoneyRequest(payer.id, amountMinor, currency))

internal suspend fun Person.decline(requestId: String): HttpResponse =
    call(HttpMethod.Put, "$TRANSFERS/requests/$requestId/declined")

internal suspend fun Person.cancel(requestId: String): HttpResponse =
    call(HttpMethod.Put, "$TRANSFERS/requests/$requestId/cancelled")

/** The only conversation; a transfer makes one a moment after the money has moved. */
internal suspend fun Person.conversation(): String = withTimeout(10.seconds) {
    var found = conversations()
    while (found.isEmpty()) {
        delay(50.milliseconds)
        found = conversations()
    }
    found.single()
}

private suspend fun Person.conversations(): List<String> =
    call(HttpMethod.Get, "/v1/chat/conversations").read<ConversationsResponse>().conversations.map { it.id }

internal suspend fun Person.messages(): List<MessageResponse> =
    call(HttpMethod.Get, "/v1/chat/conversations/${conversation()}/changes?after=0").read<ChangesResponse>().messages

internal fun person(person: Person) = RecipientAccountDto(RecipientAccountDto.KIND_PERSON, person.id)

internal fun wrong(code: String): String = if (code == "000000") "000001" else "000000"

internal fun iban(value: String) = RecipientAccountDto(RecipientAccountDto.KIND_IBAN, value)

internal fun bank(test: suspend (olena: Person, taras: Person) -> Unit) = withServer { olena, _, postgres ->
    test(olena, olena.signUp("Taras").also { postgres.confirmIdentity(it, "Taras") })
}

/** With the database, to change what only time changes. */
internal fun bankWithDatabase(
    settings: Map<String, String> = emptyMap(),
    test: suspend (olena: Person, taras: Person, postgres: PostgreSQLContainer) -> Unit,
) =
    withServer(settings) { olena, _, postgres ->
        test(olena, olena.signUp("Taras").also { postgres.confirmIdentity(it, "Taras") }, postgres)
    }

internal fun bankWithMail(test: suspend (olena: Person, mailpit: GenericContainer<*>) -> Unit) =
    withServer { olena, mailpit, _ -> test(olena, mailpit) }

private fun withServer(
    settings: Map<String, String> = emptyMap(),
    test: suspend (olena: Person, mailpit: GenericContainer<*>, postgres: PostgreSQLContainer) -> Unit,
) =
    withPostgres { postgres ->
        withMailpit { mailpit ->
            withRates { ratesUrl ->
                testApplication {
                    serverOn(postgres, mailpit, ratesUrl, settings = settings)
                    val olena = signUp(mailpit, "Olena").also { postgres.confirmIdentity(it, "Olena") }
                    test(olena, mailpit, postgres)
                }
            }
        }
    }

/** As after a passed check, which takes a while and is tested in [KycServerTest]. */
internal fun PostgreSQLContainer.confirmIdentity(person: Person, firstName: String) =
    DatabaseConfig(jdbcUrl, username, password).confirmIdentity(person, firstName)

internal fun DatabaseConfig.confirmIdentity(person: Person, firstName: String) {
    DriverManager.getConnection(url, user, password).use { connection ->
        val sql = "INSERT INTO kyc_application (user_id, id, status, first_name, last_name) " +
            "VALUES (?::uuid, gen_random_uuid(), 'approved', ?, 'Koval')"
        connection.prepareStatement(sql).use { statement ->
            statement.setString(1, person.id)
            statement.setString(2, firstName)
            statement.executeUpdate()
        }
    }
}

/** For what only time changes. */
internal fun PostgreSQLContainer.execute(sql: String) {
    DriverManager.getConnection(jdbcUrl, username, password).use { it.createStatement().use { s -> s.execute(sql) } }
}

/** Answers like Frankfurter: a hryvnia is always two cents of any currency. */
internal fun withRates(test: (url: String) -> Unit) {
    val rates = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    rates.createContext("/v2/rates") { exchange ->
        val body = listOf("EUR", "USD")
            .joinToString(prefix = "[", postfix = "]") {
                """{"date":"2026-12-22","base":"UAH","quote":"$it","rate":0.02}"""
            }
            .toByteArray()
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

internal const val ACCOUNTS = "/v1/accounts"
internal const val TRANSFERS = "/v1/transfers"
internal const val GERMAN_IBAN = "DE89370400440532013000"
