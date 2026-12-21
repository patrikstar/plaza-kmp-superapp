package io.github.patrikstar.plaza.feature.chat.data

import kotlin.random.Random

/** What [SimulatedPeople] say: a line for the first topic my message mentions; in Ukrainian if it has Cyrillic. */
internal object ScriptedReplies {

    /** For a message that asks for one: thanks, or a joke. */
    fun reactionTo(text: String): String? {
        val words = text.lowercase().split(notALetter)
        return reactions.firstOrNull { (stems, _) -> words.any { word -> stems.any(word::startsWith) } }?.second
    }

    enum class Language { English, Ukrainian }

    fun languageOf(text: String): Language =
        if (text.any { it in '\u0400'..'\u04FF' }) Language.Ukrainian else Language.English

    /** "How much do I owe you?", "Скільки я тобі винен?" */
    fun asksWhatIOwe(text: String): Boolean {
        val words = text.lowercase().split(notALetter)
        return text.trimEnd().endsWith('?') && words.any { word -> debtStems.any(word::startsWith) }
    }

    /** They paid what I asked for. */
    fun paid(language: Language): String = when (language) {
        Language.English -> "Sent it, have a look 🙂"
        Language.Ukrainian -> "Надсилаю, перевір 🙂"
    }

    /** My money got to them. */
    fun received(language: Language): String = when (language) {
        Language.English -> "It’s here, thank you!"
        Language.Ukrainian -> "Гроші прийшли, дякую!"
    }

    /** My money came back to me. */
    fun cameBack(language: Language): String = when (language) {
        Language.English -> "Nothing has arrived. Did it come back to you?"
        Language.Ukrainian -> "Нічого не прийшло. Може, повернулося тобі?"
    }

    fun replyTo(text: String, random: Random): String {
        val lower = text.lowercase()
        val script = if (languageOf(text) == Language.Ukrainian) ukrainian else english
        val words = lower.split(notALetter)
        val topic = script.topics.firstOrNull { topic -> words.any { word -> topic.stems.any(word::startsWith) } }
        val lines = topic?.lines ?: if (lower.trimEnd().endsWith('?')) script.toQuestion else script.toAnything
        return lines.random(random)
    }

    private class Topic(val stems: List<String>, val lines: List<String>)

    private class Script(val topics: List<Topic>, val toQuestion: List<String>, val toAnything: List<String>)

    private val notALetter = Regex("[^\\p{L}]+")

    private val debtStems = listOf("owe", "debt", "винен", "винна", "борг")

    private val reactions = listOf(
        listOf("thank", "thx", "дяку", "спасиб") to "❤️",
        listOf("haha", "lol", "joke", "хаха", "жарт") to "😂",
        listOf("great", "done", "paid", "супер", "готово", "оплатив", "оплатила") to "👍",
    )

    private val english = Script(
        topics = listOf(
            Topic(listOf("thank", "thx"), listOf("Any time!", "You’re welcome 🙂", "No problem")),
            Topic(
                listOf("money", "pay", "paid", "owe", "debt", "bill"),
                listOf("I’ll check the numbers in Split", "Let’s settle up tonight", "Got it, I’ll look at my balance"),
            ),
            Topic(
                listOf("dinner", "lunch", "pizza", "food", "coffee"),
                listOf("I’m in! What time?", "Only if there’s dessert", "Sounds tasty, let’s go"),
            ),
            Topic(
                listOf("trip", "ticket", "hotel", "train", "travel"),
                listOf("I’ll look at the tickets", "Can we leave a bit earlier?", "I’ve already started packing"),
            ),
            Topic(
                listOf("hi", "hey", "hello", "morning"),
                listOf("Hey! How are you?", "Hi there 👋", "Hello! What’s up?"),
            ),
        ),
        toQuestion = listOf("Good question, let me think", "I think so", "Not sure yet, I’ll tell you tonight"),
        toAnything = listOf(
            "Got it 👍",
            "Sounds good",
            "Okay, let’s do that",
            "Ha, true",
            "I’ll write you a bit later",
        ),
    )

    private val ukrainian = Script(
        topics = listOf(
            Topic(listOf("дяку", "спасиб"), listOf("Будь ласка!", "Нема за що 🙂", "Звертайся")),
            Topic(
                listOf("грош", "плат", "заплат", "оплат", "борг", "винен", "винна", "рахун"),
                listOf("Гляну цифри в Split", "Розрахуймося ввечері", "Добре, перевірю баланс"),
            ),
            Topic(
                listOf("вечер", "обід", "піц", "їж", "кав"),
                listOf("Я за! О котрій?", "Тільки якщо буде десерт", "Звучить смачно, ходімо"),
            ),
            Topic(
                listOf("поїзд", "квит", "готел", "подорож"),
                listOf("Подивлюся квитки", "Можемо виїхати трохи раніше?", "Я вже почав збиратися"),
            ),
            Topic(listOf("прив", "вітаю", "добр"), listOf("Привіт! Як справи?", "Вітаю 👋", "Привіт! Що нового?")),
        ),
        toQuestion = listOf("Гарне питання, дай подумати", "Думаю, так", "Ще не знаю, скажу ввечері"),
        toAnything = listOf(
            "Зрозуміло 👍",
            "Звучить добре",
            "Гаразд, так і зробимо",
            "Ха, точно",
            "Напишу трохи згодом",
        ),
    )
}
