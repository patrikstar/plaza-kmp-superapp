package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.accounts.contract.AccountsSignal
import io.github.patrikstar.plaza.feature.accounts.contract.CardFrozenRequest
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.chat.contract.LiveSignal
import io.github.patrikstar.plaza.feature.chat.contract.MessageRequest
import io.github.patrikstar.plaza.feature.chat.contract.ReactionRequest
import io.github.patrikstar.plaza.feature.profile.contract.DeleteProfileRequest
import io.github.patrikstar.plaza.feature.transfers.contract.OwnTransferRequest
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferKinds
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.RateResponse
import io.github.patrikstar.plaza.feature.transfers.contract.RecipientAccountDto
import io.github.patrikstar.plaza.feature.transfers.contract.TransfersApiErrorCodes
import io.github.patrikstar.plaza.feature.transfers.contract.TransfersSignal
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.websocket.close
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout

/** Two people and their money on the real server and PostgreSQL; only the exchange rates are made up. Needs Docker. */
class TransfersServerTest {

    @Test
    fun aTransferConvertsAtTheRateTheUserSaw() = bank { olena, _ ->
        val hryvnia = olena.opened("Main", "UAH")
        val euro = olena.opened("Euro", "EUR")
        val rate = olena.call(HttpMethod.Get, "$TRANSFERS/rate?from=UAH&to=EUR").read<RateResponse>().rate
        assertEquals("0.02", rate)
        // Frankfurter knows no such rate here: no guess instead.
        assertProblem(
            olena.call(HttpMethod.Get, "$TRANSFERS/rate?from=UAH&to=USD"),
            HttpStatusCode.ServiceUnavailable,
            ApiErrorCodes.SERVER_UNAVAILABLE,
        )

        val id = UUID.randomUUID().toString()
        val request = OwnTransferRequest(hryvnia.id, euro.id, 1_000_00, rate)
        repeat(2) { olena.transfer(request, id).expect(HttpStatusCode.NoContent) }

        assertEquals(listOf(49_000_00L, 20_00L), olena.changes().accounts.map { it.balanceMinor })
        val lines = olena.changes().transactions.drop(1)
        assertEquals(
            listOf(TransactionKinds.TRANSFER_OUT to "Euro", TransactionKinds.TRANSFER_IN to "Main"),
            lines.map { it.kind to it.title },
        )
        val refused = listOf(
            olena.transfer(request.copy(amountMinor = 5), id) to TransfersApiErrorCodes.IDEMPOTENCY_CONFLICT,
            olena.transfer(request.copy(rate = "0.03")) to TransfersApiErrorCodes.RATE_CHANGED,
            olena.transfer(request.copy(amountMinor = 49_000_01)) to TransfersApiErrorCodes.INSUFFICIENT_FUNDS,
        )
        refused.forEach { (answer, code) -> assertProblem(answer, HttpStatusCode.Conflict, code) }
        assertProblem(
            olena.transfer(request.copy(amountMinor = 1)),
            HttpStatusCode.UnprocessableEntity,
            TransfersApiErrorCodes.AMOUNT_TOO_SMALL,
        )
        assertProblem(
            olena.transfer(OwnTransferRequest(euro.id, euro.id, 1)),
            HttpStatusCode.UnprocessableEntity,
            TransfersApiErrorCodes.SAME_ACCOUNT,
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

        assertEquals(AccountsSignal.CHANGED, live.nextText())
        live.close()
        val received = taras.changes().transactions.last()
        assertEquals(TransactionKinds.PAYMENT_IN to "Olena Koval", received.kind to received.title)
        assertEquals(100_00L to null, received.amountMinor to received.paymentId)
        val bank = olena.changes()
        assertEquals(49_900_00, bank.accounts.single().balanceMinor)
        assertEquals(PaymentStatuses.COMPLETED, bank.transactions.last().status)
        assertEquals("Friend" to card.number, olena.transfers().recipients.single().let { it.name to it.account.value })
    }

    @Test
    fun aRecipientMustExistAndTakeTheCurrency() = bank { olena, taras ->
        val from = olena.opened("Main", "UAH")
        val euro = taras.opened("Euro", "EUR")

        val refused = listOf(
            olena.pay(from, iban(euro.iban), 1_00) to TransfersApiErrorCodes.RECIPIENT_CURRENCY,
            olena.pay(from, iban(GERMAN_IBAN), 1_00) to TransfersApiErrorCodes.RECIPIENT_CURRENCY,
            olena.pay(from, iban(UNUSED_PLAZA_IBAN), 1_00) to TransfersApiErrorCodes.RECIPIENT_NOT_FOUND,
            olena.pay(from, iban(from.iban), 1_00) to TransfersApiErrorCodes.SAME_ACCOUNT,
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
        assertEquals(listOf("pending", "pending"), sent.transactions.drop(1).map { it.status })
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
        assertEquals(200_00L to PaymentStatuses.REJECTED, refund.amountMinor to refund.status)
        assertEquals(
            PaymentResponse.REJECTION_ACCOUNT_CLOSED,
            olena.transfers().payments.single { it.id == refund.paymentId }.rejection,
        )
        assertEquals(
            listOf(PaymentStatuses.COMPLETED, PaymentStatuses.REJECTED),
            settled.transactions.filter { it.kind == TransactionKinds.PAYMENT_OUT }
                .sortedByDescending { it.amountMinor }
                .map { it.status },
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
            TransfersApiErrorCodes.CODE_REQUIRED,
        )
        assertEquals(6, olena.requestCode(from, to, LARGE, id).codeLength)
        val code = mailpit.lastCode()

        val refused = listOf(
            olena.pay(from, to, LARGE, id = id, code = wrong(code)) to TransfersApiErrorCodes.CODE_INVALID,
            olena.pay(from, to, LARGE + 1, id = id, code = code) to TransfersApiErrorCodes.CODE_EXPIRED,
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

        val expected = List(2) { TransfersApiErrorCodes.CODE_INVALID } + List(2) { TransfersApiErrorCodes.CODE_EXPIRED }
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
            taras.transfer(OwnTransferRequest(hers.id, his.id, 1_00)),
            taras.call(HttpMethod.Put, "$ACCOUNTS/cards/${card.id}/frozen", CardFrozenRequest(true)),
        )
        attempts.forEach { assertProblem(it, HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND) }

        olena.call(HttpMethod.Put, "$ACCOUNTS/cards/${card.id}/frozen", CardFrozenRequest(true))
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

        olena.call(HttpMethod.Post, "/v1/profile/delete", DeleteProfileRequest(Person.PASSWORD))
            .expect(HttpStatusCode.NoContent)

        assertEquals(50_100_00, taras.changes().accounts.single().balanceMinor)
        assertProblem(
            taras.pay(to, iban(from.iban), 1_00),
            HttpStatusCode.UnprocessableEntity,
            TransfersApiErrorCodes.RECIPIENT_NOT_FOUND,
        )
    }

    @Test
    fun moneyToAPersonShowsUpInTheirChat() = bank { olena, taras ->
        val from = olena.opened("Main", "UAH")
        taras.opened("Main", "UAH")
        assertEquals(listOf("UAH"), olena.canReceive(taras))
        val live = taras.connect()
        live.nextText() // Connected.

        val id = UUID.randomUUID().toString()
        repeat(2) { olena.pay(from, person(taras), 100_00, id = id).expect(HttpStatusCode.NoContent) }

        assertEquals(
            listOf(AccountsSignal.CHANGED, TransfersSignal.CHANGED),
            listOf(live.nextText(), live.nextText()),
        )
        assertIs<LiveSignal.Changed>(LiveSignal.decode(live.nextText()))
        live.close()
        for (reader in listOf(olena, taras)) {
            val card = reader.messages().single()
            assertEquals(Triple(id, olena.id, ""), Triple(card.transferId, card.senderId, card.text))
            val shown = reader.transfers().personTransfers.single()
            val expected = PersonTransferResponse(
                id = id,
                kind = PersonTransferKinds.SENT,
                payerId = olena.id,
                receiverId = taras.id,
                amountMinor = 100_00,
                currency = "UAH",
                status = PersonTransferStatuses.COMPLETED,
            )
            assertEquals(expected, shown)
        }
        assertEquals(50_100_00, taras.changes().accounts.single().balanceMinor)
        val mine = olena.transfers()
        assertEquals("Taras Koval", mine.payments.single().recipientName)
        assertEquals(emptyList(), mine.recipients)
        assertEquals(emptyList(), olena.transfers(after = mine.version).personTransfers)
    }

    @Test
    fun aMessageWithMoneyCannotBeChanged() = bank { olena, taras ->
        val from = olena.opened("Main", "UAH")
        taras.opened("Main", "UAH")
        olena.pay(from, person(taras), 100_00).expect(HttpStatusCode.NoContent)
        val card = olena.messages().single()

        val message = "/v1/chat/conversations/${olena.conversation()}/messages/${card.id}"
        assertEquals(HttpStatusCode.Conflict, olena.call(HttpMethod.Put, message, MessageRequest("Free")).status)
        assertEquals(HttpStatusCode.Conflict, olena.call(HttpMethod.Delete, message).status)
        taras.call(
            HttpMethod.Put,
            "$message/reaction",
            ReactionRequest("\uD83D\uDC4D"),
        ).expect(HttpStatusCode.NoContent)
        assertEquals(card.transferId, olena.messages().single().transferId)
    }

    @Test
    fun aRequestIsPaidOnce() = bank { olena, taras ->
        val hers = olena.opened("Main", "UAH")
        taras.opened("Main", "UAH")
        val request = UUID.randomUUID().toString()
        repeat(2) { taras.ask(olena, 250_00, id = request).expect(HttpStatusCode.NoContent) }
        assertEquals(
            Triple(PersonTransferKinds.REQUEST, olena.id, PersonTransferStatuses.OPEN),
            olena.transfers().personTransfers.single().let { Triple(it.kind, it.payerId, it.status) },
        )
        assertEquals(taras.id, olena.messages().single().senderId)
        // Exactly what was asked for.
        assertProblem(
            olena.pay(hers, person(taras), 200_00, requestId = request),
            HttpStatusCode.NotFound,
            ApiErrorCodes.NOT_FOUND,
        )

        val statuses = coroutineScope {
            List(5) { async { olena.pay(hers, person(taras), 250_00, requestId = request).status } }.awaitAll()
        }

        assertEquals(1, statuses.count { it == HttpStatusCode.NoContent })
        assertEquals(50_250_00, taras.changes().accounts.single().balanceMinor)
        for (reader in listOf(olena, taras)) {
            assertEquals(PersonTransferStatuses.COMPLETED, reader.transfers().personTransfers.single().status)
            assertEquals(1, reader.messages().size)
        }
        for (late in listOf(olena.decline(request), taras.cancel(request))) {
            assertProblem(late, HttpStatusCode.Conflict, TransfersApiErrorCodes.REQUEST_CLOSED)
        }
    }

    @Test
    fun aRequestIsDeclinedByThePayerAndCancelledByItsAuthor() = bank { olena, taras ->
        val hers = olena.opened("Main", "UAH")
        taras.opened("Main", "UAH")
        val declined = UUID.randomUUID().toString()
        val cancelled = UUID.randomUUID().toString()
        for (id in listOf(declined, cancelled)) taras.ask(olena, 10_00, id = id).expect(HttpStatusCode.NoContent)
        for (notTheirs in listOf(taras.decline(declined), olena.cancel(cancelled))) {
            assertProblem(notTheirs, HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        }

        repeat(2) { olena.decline(declined).expect(HttpStatusCode.NoContent) }
        repeat(2) { taras.cancel(cancelled).expect(HttpStatusCode.NoContent) }

        assertEquals(
            mapOf(declined to PersonTransferStatuses.DECLINED, cancelled to PersonTransferStatuses.CANCELLED),
            taras.transfers().personTransfers.associate { it.id to it.status },
        )
        for (closed in listOf(declined, cancelled)) {
            assertProblem(
                olena.pay(hers, person(taras), 10_00, requestId = closed),
                HttpStatusCode.Conflict,
                TransfersApiErrorCodes.REQUEST_CLOSED,
            )
        }
        assertEquals(50_000_00, olena.changes().accounts.single().balanceMinor)
    }

    @Test
    fun thePersonMustHaveAnAccountInTheCurrency() = bank { olena, taras ->
        val hers = olena.opened("Main", "UAH")
        assertEquals(emptyList(), olena.canReceive(taras))
        val refused = listOf(
            olena.pay(hers, person(taras), 1_00) to TransfersApiErrorCodes.RECIPIENT_CURRENCY,
            olena.pay(hers, person(olena), 1_00) to TransfersApiErrorCodes.SAME_ACCOUNT,
            // Nowhere for the money to arrive.
            olena.ask(taras, 1_00, currency = "EUR") to TransfersApiErrorCodes.RECIPIENT_CURRENCY,
            olena.ask(olena, 1_00) to TransfersApiErrorCodes.SAME_ACCOUNT,
        )
        refused.forEach { (answer, code) -> assertProblem(answer, HttpStatusCode.UnprocessableEntity, code) }
        val nobody = RecipientAccountDto(RecipientAccountDto.KIND_PERSON, UUID.randomUUID().toString())
        assertProblem(olena.pay(hers, nobody, 1_00), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        assertEquals(emptyList(), olena.transfers().personTransfers)
    }

    private companion object {
        /** From this amount on a payment needs a code. */
        const val LARGE = 10_000_00L
        const val UKRAINIAN_IBAN = "UA213223130000026007233566001"
        const val UNUSED_PLAZA_IBAN = "UA869999990000000000000000000"

        /** Another bank's card; four zeros at the end mean that its account is closed. */
        const val CLOSED_CARD = "4111111000030000"
    }
}
