package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.chat.contract.MessageResponse
import io.github.patrikstar.plaza.feature.chat.contract.PersonResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferKinds
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferResponse
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** The chats a demo starts with; the last lines of Kateryna are unread. */
internal fun demoConversations(now: Instant): List<DemoConversation> = listOf(
    conversation("marta", demoMarta, end = now - MARTA_CHAT_ENDED, martaTalks, martaAnswers),
    conversation("danylo", demoDanylo, end = now - 1.days, danyloTalks, danyloAnswers),
    conversation("kateryna", demoKateryna, end = now - 20.minutes, katerynaTalks, katerynaAnswers, unread = 2),
)

/** Nobody has written yet. As on the server, whoever is met by their id keeps their email to themselves (ADR-050). */
internal fun newDemoConversation(who: DemoPerson) = DemoConversation(
    id = "demo-chat-${who.id}",
    person = PersonResponse(who.id, who.name),
    answers = sellerAnswers,
    history = emptyList(),
    myReadUpTo = 0,
)

/** One talk a day, the last one ending at [end], a line every two minutes. */
private fun conversation(
    key: String,
    who: DemoPerson,
    end: Instant,
    talks: List<List<Line>>,
    answers: List<String>,
    unread: Int = 0,
): DemoConversation {
    val person = PersonResponse(who.id, who.name, who.email)
    val history = talks.flatMapIndexed { talk, lines ->
        lines.mapIndexed { index, line ->
            val sentAt = end - (talks.lastIndex - talk).days - (2 * (lines.lastIndex - index)).minutes
            MessageResponse(
                id = "demo-$key-$talk-$index",
                senderId = if (line.isMine) DEMO_USER else person.id,
                text = line.text,
                sentAt = sentAt.toEpochMilliseconds(),
                version = 0,
                transferId = line.transferId,
            )
        }
    }
    return DemoConversation(
        id = "demo-chat-$key",
        person = person,
        answers = answers,
        history = history,
        myReadUpTo = history[history.lastIndex - unread].sentAt,
    )
}

private class Line(val text: String, val isMine: Boolean, val transferId: String? = null)

private fun me(text: String) = Line(text, isMine = true)

private fun them(text: String) = Line(text, isMine = false)

/** Whoever sent the money, or asked for it, says so. */
private fun money(transfer: PersonTransferResponse): Line {
    val authorId = if (transfer.kind == PersonTransferKinds.SENT) transfer.payerId else transfer.receiverId
    return Line(text = "", isMine = authorId == DEMO_USER, transferId = transfer.id)
}

private val martaTalks = listOf(
    listOf(
        me("Do you still have that book about design systems?"),
        them("On my desk. Want it?"),
        me("Yes please, for a week or two"),
        them("I’ll bring it on Thursday"),
    ),
    listOf(
        them("How is the reading going?"),
        me("Chapter three. The part on tokens is great"),
        them("Wait for chapter six"),
    ),
    listOf(
        me("Are you going to the meetup next week?"),
        them("Thinking about it. Who is speaking?"),
        me("Two talks on Kotlin and one on accessibility"),
        them("Then I’m in"),
    ),
    listOf(
        them("The accessibility talk was the best one"),
        me("Same for me. I tried TalkBack on my app at once"),
        them("And?"),
        me("Three buttons without a label. Fixed now"),
        them("That’s the spirit"),
    ),
    listOf(
        them("Any plans for the holidays?"),
        me("Family first, then a few days in the mountains"),
        them("Sounds perfect. Send photos"),
        me("I will! And here is my half of the lunch"),
        money(demoSentToMarta),
    ),
)

private val martaAnswers = listOf(
    "Sounds good!",
    "Tell me more over lunch?",
    "I’ll think about it and write you tomorrow",
)

private val sellerAnswers = listOf(
    "Hi! Yes, it’s still for sale",
    "I can meet you after six, or on Saturday",
    "Sure, no problem",
)

private val danyloTalks = listOf(
    listOf(
        them("Are we still playing on Saturday?"),
        me("Yes, court three at ten"),
        them("I’ll bring the balls"),
    ),
    listOf(
        them("Good game! My legs disagree"),
        me("Same time next week?"),
        them("If I can walk by then"),
        them("The court was 800, so half of it from you"),
        money(demoAskedByDanylo),
    ),
)

private val danyloAnswers = listOf("Deal", "Court three again?", "See you there")

private val katerynaTalks = listOf(
    listOf(
        me("Hi! Did the parcel arrive?"),
        them("Not yet, it says tomorrow"),
        me("I paid the courier for both of us"),
        money(demoAskedOfKateryna),
    ),
    listOf(
        them("The parcel is here!"),
        them("Can you pick it up this evening?"),
    ),
)

private val katerynaAnswers = listOf("Great, I’m home after six", "Thank you!", "Ring twice, the bell is quiet")
