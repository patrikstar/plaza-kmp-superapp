package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.feature.chat.database.ChatContactEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatMessageEntity
import io.github.patrikstar.plaza.feature.chat.domain.ContactId
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** The chats a new install starts with: a long one (more than a page), a short one with a request for
 * money, and one with unread messages. */
internal object DemoChats {
    // Card numbers, made up: a card takes any currency, an IBAN only its country's.
    private val marta =
        ChatContactEntity(
            id = "demo-marta",
            name = "Marta Shevchenko",
            splitMemberId = null,
            account = "4149620011223343",
        )
    private val danylo =
        ChatContactEntity(id = "demo-danylo", name = "Danylo Koval", splitMemberId = null, account = "5168750099887769")
    private val kateryna =
        ChatContactEntity(
            id = "demo-kateryna",
            name = "Kateryna Moroz",
            splitMemberId = null,
            account = "4441110066554433",
        )

    val contacts: List<ChatContactEntity> = listOf(marta, danylo, kateryna)

    /** Everything up to [now]; the last [UNREAD_FROM_KATERYNA] lines of Kateryna are unread. */
    fun messages(now: Instant): List<ChatMessageEntity> =
        talks(marta, now - 3.hours, martaTalks) +
            talks(danylo, now - 1.days, danyloTalks) +
            talks(kateryna, now - 20.minutes, katerynaTalks).let { messages ->
                val read = messages.size - UNREAD_FROM_KATERYNA
                messages.mapIndexed { index, message -> if (index < read) message else message.copy(isUnread = true) }
            }

    fun conversationId(contact: ChatContactEntity): String = ConversationId.direct(ContactId(contact.id)).value

    /** One talk a day, the last one ending at [end], a line every two minutes. */
    private fun talks(contact: ChatContactEntity, end: Instant, talks: List<List<Line>>): List<ChatMessageEntity> =
        talks.flatMapIndexed { day, lines ->
            lines.mapIndexed { index, line ->
                val sentAt = end - (talks.lastIndex - day).days - (2 * (lines.lastIndex - index)).minutes
                ChatMessageEntity(
                    id = "${contact.id}-$day-$index",
                    conversationId = conversationId(contact),
                    senderId = contact.id.takeUnless { line.isMine },
                    text = line.text,
                    sentAt = sentAt.toEpochMilliseconds(),
                    status = MessageStatus.Read.key.takeIf { line.isMine },
                    isUnread = false,
                    money = line.asksFor?.let { openRequest(it).toColumns() },
                )
            }
        }

    private class Line(val text: String, val isMine: Boolean, val asksFor: Money? = null)

    private fun me(text: String) = Line(text, isMine = true)

    private fun them(text: String) = Line(text, isMine = false)

    const val UNREAD_FROM_KATERYNA: Int = 2

    private val martaTalks = listOf(
        listOf(
            them("Hi! Did you get home all right?"),
            me("Yes, just walked in. The last tram was empty"),
            them("Lucky! Mine was packed"),
            me("Thanks for the evening, it was fun"),
        ),
        listOf(
            me("Do you still have that book about design systems?"),
            them("On my desk. Want it?"),
            me("Yes please, for a week or two"),
            them("I’ll bring it on Thursday"),
        ),
        listOf(
            them("The book is with me, second floor kitchen"),
            me("Coming down in five"),
            them("Bring coffee 😄"),
            me("Deal"),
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
            me("I’ll register us both"),
        ),
        listOf(
            me("We’re on the list for the meetup"),
            them("Perfect, thank you!"),
            them("Shall we eat something before?"),
            me("There’s a new ramen place next door"),
        ),
        listOf(
            them("Rain all day again"),
            me("At least it’s good for reading"),
            them("True. Chapter six?"),
            me("Chapter six. You were right"),
        ),
        listOf(
            me("Leaving now, see you at the ramen place"),
            them("I have a table by the window"),
            me("Be there in ten"),
        ),
        listOf(
            them("The accessibility talk was the best one"),
            me("Same for me. I tried TalkBack on my app at once"),
            them("And?"),
            me("Three buttons without a label. Fixed now"),
            them("That’s the spirit"),
        ),
        listOf(
            them("Can you recommend a dentist?"),
            me("Mine is good, I’ll look up the number"),
            them("Thank you, no rush"),
        ),
        listOf(
            me("Finished the book. Returning it tomorrow"),
            them("Keep it till Monday, I’m out of office"),
            me("Okay, Monday then"),
        ),
        listOf(
            them("Back at work. So many emails"),
            me("Welcome back! The book is on your desk"),
            them("Found it, and the chocolate too. Thank you!"),
            me("A small library fee"),
        ),
        listOf(
            them("Any plans for the holidays?"),
            me("Family first, then a few days in the mountains"),
            them("Sounds perfect. Send photos"),
        ),
        listOf(
            me("Do you want to see the new version of my app?"),
            them("Of course! Lunch tomorrow?"),
            me("One o’clock, the usual place"),
            them("See you there"),
        ),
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
            Line("", isMine = false, asksFor = Money(350_00, Currency.UAH)),
            them("Your half of the court"),
        ),
    )

    private val katerynaTalks = listOf(
        listOf(
            me("Hi! Did the parcel arrive?"),
            them("Not yet, it says tomorrow"),
        ),
        listOf(
            them("The parcel is here!"),
            them("Can you pick it up this evening?"),
        ),
    )
}
