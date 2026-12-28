package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.accounts.contract.AccountChangesResponse
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsApiErrorCodes
import io.github.patrikstar.plaza.feature.accounts.contract.CardFrozenRequest
import io.github.patrikstar.plaza.feature.accounts.contract.IssueCardRequest
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.OwnTransferRequest
import io.github.patrikstar.plaza.feature.transfers.contract.RecipientAccountDto
import io.github.patrikstar.plaza.feature.transfers.contract.TransfersApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.websocket.close
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout

/** Accounts and cards of two people on the real server and PostgreSQL. Needs Docker. */
class AccountsServerTest {

    @Test
    fun theFirstAccountComesWithAWelcomeBonusOnceAndNoCard() = bank { olena, _ ->
        assertEquals(AccountChangesResponse(0, emptyList(), emptyList(), emptyList(), false), olena.changes())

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
            AccountsApiErrorCodes.IDEMPOTENCY_CONFLICT,
        )
        assertProblem(
            taras.open("Main", "UAH", first.id),
            HttpStatusCode.Conflict,
            AccountsApiErrorCodes.IDEMPOTENCY_CONFLICT,
        )
        assertEquals(emptyList(), taras.changes().accounts)
        assertProblem(olena.open("Extra", "UAH"), HttpStatusCode.Conflict, AccountsApiErrorCodes.CURRENCY_TAKEN)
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
            AccountsApiErrorCodes.IDEMPOTENCY_CONFLICT,
        )
    }

    @Test
    fun aClosedAccountKeepsOnlyItsHistory() = bank { olena, taras ->
        val main = olena.opened("Main", "UAH")
        val euro = olena.opened("Euro", "EUR")
        val card = olena.issuedCard(euro)
        val his = taras.opened("Main", "UAH")
        assertProblem(olena.close(main), HttpStatusCode.Conflict, AccountsApiErrorCodes.NOT_EMPTY)
        assertProblem(taras.close(euro), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)

        val transfer = UUID.randomUUID().toString()
        val there = OwnTransferRequest(main.id, euro.id, 100_00, rate = "0.02")
        olena.transfer(there, transfer).expect(HttpStatusCode.NoContent)
        olena.pay(euro, iban(GERMAN_IBAN), 2_00).expect(HttpStatusCode.NoContent)
        assertProblem(olena.close(euro), HttpStatusCode.Conflict, AccountsApiErrorCodes.PAYMENT_PENDING)
        withTimeout(15.seconds) {
            while (olena.changes().transactions.any { it.status == TransactionStatuses.PENDING }) {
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
            olena.call(HttpMethod.Put, "$ACCOUNTS/cards/${card.id}/frozen", CardFrozenRequest(true)),
        )) {
            assertProblem(refused, HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        }
        for (number in listOf(iban(euro.iban), RecipientAccountDto(RecipientAccountDto.KIND_CARD, card.number))) {
            assertProblem(
                taras.pay(his, number, 1_00),
                HttpStatusCode.UnprocessableEntity,
                TransfersApiErrorCodes.RECIPIENT_NOT_FOUND,
            )
        }
    }

    @Test
    fun aClosedCardIsGoneForGoodAndTheMoneyStays() = bank { olena, taras ->
        val main = olena.opened("Main", "UAH")
        val his = taras.opened("Main", "UAH")
        val card = olena.issuedCard(main)
        assertProblem(taras.close(card), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)

        val before = olena.changes().version
        repeat(2) { olena.close(card).expect(HttpStatusCode.NoContent) }

        val bank = olena.changes()
        assertEquals(before + 1, bank.version)
        assertNotNull(bank.cards.single().closedAt)
        assertEquals(50_000_00L, bank.accounts.single().balanceMinor)
        assertProblem(
            olena.call(HttpMethod.Put, "$ACCOUNTS/cards/${card.id}/frozen", CardFrozenRequest(true)),
            HttpStatusCode.NotFound,
            ApiErrorCodes.NOT_FOUND,
        )
        assertProblem(
            taras.pay(his, RecipientAccountDto(RecipientAccountDto.KIND_CARD, card.number), 1_00),
            HttpStatusCode.UnprocessableEntity,
            TransfersApiErrorCodes.RECIPIENT_NOT_FOUND,
        )
        // The account goes on, also with a new card.
        olena.issueCard(IssueCardRequest(main.id, "visa")).expect(HttpStatusCode.NoContent)
        assertEquals(listOf(true, false), olena.changes().cards.map { it.closedAt != null })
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
            AccountsApiErrorCodes.IDEMPOTENCY_CONFLICT,
        )
        assertEquals(0, taras.changes().cards.size)
    }
}
