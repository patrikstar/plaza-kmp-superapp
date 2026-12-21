package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.feature.banking.api.IncomingPayment
import io.github.patrikstar.plaza.feature.banking.api.IncomingPayments
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPayment
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPaymentsSource
import io.github.patrikstar.plaza.feature.chat.domain.ContactId
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.domain.Message
import io.github.patrikstar.plaza.feature.chat.domain.MessageAuthor
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import io.github.patrikstar.plaza.feature.split.api.SplitGroupMember
import io.github.patrikstar.plaza.feature.split.api.SplitGroupMembers
import io.github.patrikstar.plaza.feature.split.api.SplitMembersSource
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.datetime.TimeZone

/** The whole data layer on one in-memory database, with a hand-driven clock and other side. */
internal class ChatFixture {
    val database = inMemoryDatabase()
    val dao = database.chatDao()
    val clock = FakeClock()
    val remote = FakeRemote()
    val typing = TypingPeople()
    val split = MutableStateFlow(listOf(LVIV))

    private var ids = 0
    private val newId = { "id-${++ids}" }
    private val transactions = database.transactions()

    val groupChats = SplitGroupChats(SplitMembersSource { split }, dao, transactions, newId)
    val outbox = OutboxSender(dao, transactions, remote, clock)
    val receiver = EventReceiver(dao, transactions, remote, typing, clock)
    val moneyCards = MoneyCards(FakePayments, FakePayments, dao, transactions, clock)
    val repository = repository()

    /** Another one on the same database stands in for a restart. */
    fun repository() = RoomChatRepository(dao, transactions, typing, groupChats, clock, { TimeZone.UTC }, newId)

    suspend fun openDirectChat(contactId: String = "demo-danylo"): ConversationId =
        repository.openDirectChat(ContactId(contactId)).getOrThrow()

    suspend fun messages(id: ConversationId): List<Message> =
        repository.messagesPage(id, after = null, limit = 100).getOrThrow().messages

    companion object {
        val LVIV = SplitGroupMembers(
            groupId = "lviv",
            groupName = "Weekend in Lviv",
            members = listOf(
                SplitGroupMember("olena", "Olena", isRemoved = false),
                SplitGroupMember("taras", "Taras", isRemoved = false),
            ),
        )
        val LVIV_CHAT = ConversationId.splitGroup("lviv")
    }
}

internal val Message.status: MessageStatus? get() = (author as? MessageAuthor.Me)?.status

internal class FakeClock(var time: Instant = Instant.parse("2026-12-21T12:00:00Z")) : Clock {
    override fun now(): Instant = time

    operator fun plusAssign(duration: Duration) {
        time += duration
    }
}

internal class FakeRemote : ChatRemote {
    override val isConnected = MutableStateFlow(true)
    val eventChannel = Channel<ChatEvent>(Channel.UNLIMITED)
    override val events: Flow<ChatEvent> = eventChannel.receiveAsFlow()

    val actions = mutableListOf<OutgoingAction>()
    val sent: List<OutgoingAction.Message> get() = actions.filterIsInstance<OutgoingAction.Message>()
    var answer: (OutgoingAction) -> Outcome<Unit> = { Outcome.Success(Unit) }

    override suspend fun send(action: OutgoingAction): Outcome<Unit> {
        actions += action
        return answer(action)
    }
}

/** The tests hand the payments over themselves. */
private object FakePayments : ReferencedPaymentsSource, IncomingPayments {
    override fun observePayments(referencePrefix: String): Flow<List<ReferencedPayment>> = emptyFlow()

    override suspend fun receive(payment: IncomingPayment): Boolean = true

    override fun observeReceived(idPrefix: String): Flow<Set<String>> = emptyFlow()
}
