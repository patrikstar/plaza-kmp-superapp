package io.github.patrikstar.plaza.feature.chat.data

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

class SimulatedPeopleTest {

    private val paid = mutableListOf<PersonPayment>()
    private var paymentArrives = true

    private fun TestScope.people(participants: List<String> = listOf("olena")) = SimulatedPeople(
        scope = backgroundScope,
        participants = { participants },
        pay = { payment ->
            paid += payment
            paymentArrives
        },
        newId = { "reply" },
        random = Random(1),
    )

    private fun message(id: String, text: String = "Hi") = OutgoingAction.Message("chat", id, text)

    @Test
    fun readsWritesAndAnswers() = runTest {
        val people = people()
        people.events.test {
            people.send(message("m1"))

            assertEquals(ChatEvent.MessagesRead("chat", "m1"), awaitItem())
            assertEquals(ChatEvent.TypingChanged("chat", "olena", isTyping = true), awaitItem())
            assertEquals("olena", assertIs<ChatEvent.MessageReceived>(awaitItem()).senderId)
            assertEquals(ChatEvent.TypingChanged("chat", "olena", isTyping = false), awaitItem())
        }
    }

    @Test
    fun severalMessagesInARowGetOneAnswer() = runTest {
        val people = people()
        people.events.test {
            people.send(message("m1"))
            people.send(message("m2"))

            assertEquals(ChatEvent.MessagesRead("chat", "m2"), awaitItem())
            awaitItem()
            assertIs<ChatEvent.MessageReceived>(awaitItem())
            awaitItem()
            expectNoEvents()
        }
    }

    @Test
    fun theSameMessageTwiceIsAnsweredOnce() = runTest {
        val people = people()
        people.events.test {
            people.send(message("m1"))
            repeat(4) { awaitItem() }

            assertEquals(Outcome.Success(Unit), people.send(message("m1")))
            expectNoEvents()
        }
    }

    @Test
    fun offlineNothingIsSentAndNothingArrives() = runTest {
        val people = people()
        people.events.test {
            people.send(message("m1"))
            people.setOnline(false)

            val outcome = people.send(message("m2"))

            assertEquals(ClientErrorCodes.NO_CONNECTION, assertIs<Outcome.Failure>(outcome).error.code)
            expectNoEvents()
            people.setOnline(true)
            assertEquals(ChatEvent.MessagesRead("chat", "m1"), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun thanksGetAHeartBeforeTheAnswer() = runTest {
        val people = people()
        people.events.test {
            people.send(message("m1", "Thanks!"))

            assertEquals(ChatEvent.MessagesRead("chat", "m1"), awaitItem())
            assertEquals(ChatEvent.ReactionChanged("chat", "m1", "olena", "❤️"), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun inAGroupTheAnswerQuotesMyMessage() = runTest {
        val people = people(participants = listOf("olena", "taras"))
        people.events.test {
            people.send(message("m1"))
            repeat(2) { awaitItem() }

            assertEquals("m1", assertIs<ChatEvent.MessageReceived>(awaitItem()).replyToId)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun editsDeletionsAndReactionsAreNotAnswered() = runTest {
        val people = people()
        people.events.test {
            people.send(OutgoingAction.Edit("chat", "m1", "Hello"))
            people.send(OutgoingAction.React("chat", "m1", "👍"))
            people.send(OutgoingAction.Delete("chat", "m1"))
            expectNoEvents()
        }
    }

    @Test
    fun aRequestIsPaidEvenWhenIWriteOn() = runTest {
        val people = people()
        people.events.test {
            people.send(message("m1", "").copy(money = SentMoney(Money(100_00, Currency.UAH), isRequest = true)))
            people.send(message("m2", "Hi"))
            val texts = mutableListOf<String>()
            while (texts.size < 2) (awaitItem() as? ChatEvent.MessageReceived)?.let { texts += it.text }

            assertEquals(listOf(PersonPayment("olena", "m1", Money(100_00, Currency.UAH))), paid)
            assertTrue(ScriptedReplies.paid(ScriptedReplies.Language.English) in texts)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aPaymentThatDidNotArriveIsNotAnnounced() = runTest {
        paymentArrives = false
        val people = people()
        people.events.test {
            people.send(message("m1", "").copy(money = SentMoney(Money(100_00, Currency.UAH), isRequest = true)))

            assertEquals(ChatEvent.MessagesRead("chat", "m1"), awaitItem())
            expectNoEvents()
        }
    }

    @Test
    fun moneyIsThankedForOnceItArrives() = runTest {
        val people = people()
        people.events.test {
            people.send(message("m1", "").copy(money = SentMoney(Money(100_00, Currency.UAH), isRequest = false)))
            assertEquals(ChatEvent.MessagesRead("chat", "m1"), awaitItem())
            expectNoEvents()

            repeat(2) { people.send(OutgoingAction.PaymentSettled("chat", "m1", isCompleted = true)) }
            awaitItem()

            assertEquals(
                ScriptedReplies.received(ScriptedReplies.Language.English),
                assertIs<ChatEvent.MessageReceived>(awaitItem()).text,
            )
            awaitItem()
            expectNoEvents()
        }
    }

    @Test
    fun askedWhatIOweTheyAskForMoney() = runTest {
        val people = people()
        people.events.test {
            people.send(message("m1", "How much do I owe you?"))
            repeat(2) { awaitItem() }

            val answer = assertIs<ChatEvent.MessageReceived>(awaitItem())
            assertEquals("", answer.text)
            assertTrue(answer.requestedAmount!!.isPositive)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun nobodyAnswersInAnEmptyGroup() = runTest {
        val people = people(participants = emptyList())
        people.events.test {
            assertEquals(Outcome.Success(Unit), people.send(message("m1")))
            expectNoEvents()
        }
    }

    @Test
    fun answersInTheLanguageAndTopicOfTheMessage() {
        val reply = { text: String -> ScriptedReplies.replyTo(text, Random(1)) }

        assertTrue(reply("Дякую!").any { it in '\u0400'..'\u04FF' })
        assertTrue(reply("Thanks a lot") in listOf("Any time!", "You’re welcome 🙂", "No problem"))
        // "hi" is a topic, "this" isn't.
        assertTrue(
            reply("this") in
                listOf("Got it 👍", "Sounds good", "Okay, let’s do that", "Ha, true", "I’ll write you a bit later"),
        )
    }
}
