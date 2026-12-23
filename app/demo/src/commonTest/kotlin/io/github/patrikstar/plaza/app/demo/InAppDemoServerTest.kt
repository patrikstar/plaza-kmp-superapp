package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.core.network.ServerAddress
import io.github.patrikstar.plaza.core.network.serverHttpClient
import io.github.patrikstar.plaza.feature.auth.contract.ProfileApi
import io.github.patrikstar.plaza.feature.auth.contract.ProfileFields
import io.github.patrikstar.plaza.feature.auth.contract.ProfileResponse
import io.github.patrikstar.plaza.feature.auth.contract.UpdateProfileRequest
import io.github.patrikstar.plaza.feature.banking.contract.BankingApi
import io.github.patrikstar.plaza.feature.banking.contract.BankingApiErrorCodes
import io.github.patrikstar.plaza.feature.banking.contract.BankingSignal
import io.github.patrikstar.plaza.feature.banking.contract.CardFrozenRequest
import io.github.patrikstar.plaza.feature.banking.contract.ChangesResponse
import io.github.patrikstar.plaza.feature.banking.contract.IssueCardRequest
import io.github.patrikstar.plaza.feature.banking.contract.PaymentRequest
import io.github.patrikstar.plaza.feature.banking.contract.PaymentStatuses
import io.github.patrikstar.plaza.feature.banking.contract.RateResponse
import io.github.patrikstar.plaza.feature.banking.contract.RecipientResponse
import io.github.patrikstar.plaza.feature.banking.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.banking.contract.TransferRequest
import io.github.patrikstar.plaza.feature.chat.contract.ChangesResponse as ChatChangesResponse
import io.github.patrikstar.plaza.feature.chat.contract.ChatApi
import io.github.patrikstar.plaza.feature.chat.contract.ConversationsResponse
import io.github.patrikstar.plaza.feature.chat.contract.LiveSignal
import io.github.patrikstar.plaza.feature.chat.contract.MessageRequest
import io.github.patrikstar.plaza.feature.chat.contract.MessageResponse
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationResponse
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationStatuses
import io.github.patrikstar.plaza.feature.kyc.contract.KycApi
import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.resources.get
import io.ktor.client.plugins.resources.patch
import io.ktor.client.plugins.resources.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone

/** Through the HTTP client that the app uses, so the routes and the JSON are checked too. */
@OptIn(ExperimentalCoroutinesApi::class)
class InAppDemoServerTest {

    private val now = Instant.parse("2026-12-22T15:00:00Z")

    private class Fixture(now: Instant) {
        /** A clock of its own: `runTest` skips every delay while it waits for the HTTP client. */
        private val events = TestScope()
        val server = InAppDemoServer(
            scope = events.backgroundScope,
            clock = object : Clock {
                override fun now() = now
            },
            timeZone = { TimeZone.UTC },
        )
        val http = serverHttpClient(server.engine, ServerAddress("http://localhost:8080"))
        private val signals = Channel<String>(Channel.UNLIMITED)

        init {
            events.backgroundScope.launch { server.live.open(Channel()) { signals.send(it) } }
            events.runCurrent()
        }

        fun passAMinute() {
            events.advanceTimeBy(1.minutes)
            events.runCurrent()
        }

        fun received(): List<String> = generateSequence { signals.tryReceive().getOrNull() }.toList()

        suspend fun bank(after: Long = 0): ChangesResponse = http.get(BankingApi.Changes(after)).body()

        suspend fun chats() = http.get(ChatApi.Conversations()).body<ConversationsResponse>().conversations

        suspend fun messages(id: String): List<MessageResponse> =
            http.get(ChatApi.Conversation.Changes(ChatApi.Conversation(id), after = 0))
                .body<ChatChangesResponse>().messages

        suspend fun pay(id: String, amountMinor: Long, to: RecipientResponse) =
            http.put(BankingApi.Payment(id)) {
                setBody(PaymentRequest(bank().accounts.first().id, to.name, to.account, amountMinor))
            }
    }

    private fun demo(test: suspend (Fixture) -> Unit) = runTest { test(Fixture(now)) }

    @Test
    fun theBankHasAStoryThatEndsNow() = demo { fixture ->
        val bank = fixture.bank()

        assertEquals(listOf("UAH", "EUR", "USD"), bank.accounts.map { it.currency })
        assertEquals(bank.accounts.map { it.id }, bank.cards.map { it.accountId })
        assertTrue(bank.transactions.size > 100)
        assertTrue(bank.transactions.all { it.occurredAt <= now.toEpochMilliseconds() })
        assertTrue(bank.transactions.any { it.kind == TransactionKinds.CARD_PAYMENT && it.categoryKey == "groceries" })
        for (account in bank.accounts) {
            val lines = bank.transactions.filter { it.accountId == account.id }.sortedBy { it.occurredAt }
            val balances = lines.runningFold(0L) { sum, line -> sum + line.amountMinor }
            assertTrue(balances.all { it >= 0 }, "${account.name} was below zero")
            assertEquals(account.balanceMinor, balances.last())
        }
        assertEquals(emptyList(), fixture.bank(after = bank.version).transactions)
    }

    @Test
    fun aPaymentIsPendingAndThenSettled() = demo { fixture ->
        val before = fixture.bank()
        fixture.pay("payment-1", 100_00, before.recipients.first())
        fixture.pay("payment-1", 100_00, before.recipients.first())

        val sent = fixture.bank(before.version)
        assertEquals(PaymentStatuses.PENDING, sent.transactions.single().payment?.status)
        assertEquals(before.accounts.first().balanceMinor - 100_00, sent.accounts.first().balanceMinor)

        fixture.passAMinute()
        assertEquals(PaymentStatuses.COMPLETED, fixture.bank(sent.version).transactions.single().payment?.status)
        assertContains(fixture.received(), BankingSignal.CHANGED)
    }

    @Test
    fun aPaymentToAClosedAccountComesBack() = demo { fixture ->
        val before = fixture.bank()
        fixture.pay("payment-1", 100_00, before.recipients.last())
        fixture.passAMinute()

        val after = fixture.bank(before.version)
        assertEquals(
            setOf(TransactionKinds.PAYMENT_OUT, TransactionKinds.REFUND),
            after.transactions.map { it.kind }.toSet(),
        )
        assertEquals(before.accounts.first().balanceMinor, after.accounts.first().balanceMinor)
    }

    @Test
    fun onlyThePhoneOfTheProfileChanges() = demo { fixture ->
        suspend fun profile() = fixture.http.get(ProfileApi()).body<ProfileResponse>()
        val before = profile()
        assertEquals("UA" to listOf(ProfileFields.PHONE), before.country to before.editable)

        fixture.http.patch(ProfileApi()) { setBody(UpdateProfileRequest(phone = "+4915123456789")) }
        assertEquals("+4915123456789", profile().phone)

        for (refused in listOf(UpdateProfileRequest(country = "DE"), UpdateProfileRequest(phone = "123"))) {
            assertFailsWith<ResponseException> { fixture.http.patch(ProfileApi()) { setBody(refused) } }
        }
        fixture.server.restart()
        assertEquals(before.phone, profile().phone)
    }

    @Test
    fun moneyIsConvertedBetweenAccountsAndCardsFreeze() = demo { fixture ->
        val before = fixture.bank()
        val (hryvnias, euros) = before.accounts
        val rate = fixture.http.get(BankingApi.Rate("EUR", "UAH")).body<RateResponse>().rate
        fixture.http.put(BankingApi.Transfer("transfer-1")) {
            setBody(TransferRequest(euros.id, hryvnias.id, 10_00, rate))
        }
        fixture.http.put(BankingApi.CardFrozen(before.cards.first().id)) { setBody(CardFrozenRequest(isFrozen = true)) }

        val after = fixture.bank(before.version)
        assertEquals(listOf(-10_00L, 485_00L), after.transactions.map { it.amountMinor })
        assertTrue(after.cards.first().isFrozen)
    }

    @Test
    fun anAccountGetsOneMoreCard() = demo { fixture ->
        val before = fixture.bank()
        val account = before.accounts.first()
        repeat(2) {
            fixture.http.put(BankingApi.Card("card-1")) {
                setBody(IssueCardRequest(account.id, "mastercard", "Online"))
            }
        }

        val card = fixture.bank(before.version).cards.drop(before.cards.size).single()
        assertEquals(listOf(account.id, "mastercard", "Online"), listOf(card.accountId, card.network, card.name))
        assertTrue(CardNumber.isLuhnValid(card.number))
        fixture.http.put(BankingApi.CardFrozen(card.id)) { setBody(CardFrozenRequest(isFrozen = true)) }
        val frozen = fixture.bank(before.version).cards.last()
        assertEquals("Online" to true, frozen.name to frozen.isFrozen)
    }

    @Test
    fun anEmptyAccountCloses() = demo { fixture ->
        val dollars = fixture.bank().accounts.last()
        val refused = assertFailsWith<ResponseException> { fixture.http.put(BankingApi.AccountClosed(dollars.id)) }
        assertContains(refused.response.bodyAsText(), BankingApiErrorCodes.NOT_EMPTY)

        fixture.http.put(BankingApi.Transfer("t")) {
            setBody(TransferRequest(dollars.id, fixture.bank().accounts.first().id, dollars.balanceMinor, "41.8"))
        }
        fixture.http.put(BankingApi.AccountClosed(dollars.id))

        assertEquals(listOf(false, false, true), fixture.bank().accounts.map { it.closedAt != null })
    }

    @Test
    fun refusalsAreProblemsTheAppKnows() = demo { fixture ->
        val error = assertFailsWith<ResponseException> {
            fixture.pay("payment-1", 100_000_000_00, fixture.bank().recipients.first())
        }

        assertContains(error.response.bodyAsText(), BankingApiErrorCodes.INSUFFICIENT_FUNDS)
    }

    @Test
    fun peopleReadAndAnswer() = demo { fixture ->
        val chat = fixture.chats().first()
        val history = fixture.messages(chat.id)
        fixture.http.put(ChatApi.Conversation.Message(ChatApi.Conversation(chat.id), "mine")) {
            setBody(MessageRequest("Hello!"))
        }
        fixture.passAMinute()

        val (mine, answer) = fixture.messages(chat.id).drop(history.size)
        assertEquals("Hello!" to DEMO_USER, mine.text to mine.senderId)
        assertEquals(chat.person.id, answer.senderId)
        assertTrue(answer.sentAt > mine.sentAt)
        assertTrue(fixture.chats().first().theirReadUpTo >= mine.sentAt)
        val signals = fixture.received().map { LiveSignal.decode(it) }
        assertEquals(LiveSignal.Connected, signals.first())
        assertContains(signals, LiveSignal.Typing(chat.id))
        assertContains(signals, LiveSignal.Changed(chat.id, fixture.chats().first().version))
    }

    @Test
    fun someoneIsWaitingForAnAnswer() = demo { fixture ->
        val unread = fixture.chats().sumOf { chat ->
            fixture.messages(chat.id).count { it.senderId != DEMO_USER && it.sentAt > chat.myReadUpTo }
        }

        assertEquals(2, unread)
    }

    @Test
    fun theIdentityCheckIsPassed() = demo { fixture ->
        val application = fixture.http.get(KycApi()).body<ApplicationResponse>()

        assertEquals(ApplicationStatuses.APPROVED, application.status)
        assertNotNull(application.details.lastName)
    }

    @Test
    fun aRestartForgetsEverything() = demo { fixture ->
        val before = fixture.bank()
        fixture.pay("payment-1", 100_00, before.recipients.first())
        fixture.server.restart()
        fixture.passAMinute()

        assertEquals(before, fixture.bank().copy(cards = before.cards))
    }
}
