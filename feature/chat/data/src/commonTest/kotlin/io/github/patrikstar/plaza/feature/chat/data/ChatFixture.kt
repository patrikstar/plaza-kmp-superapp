package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.feature.banking.api.IncomingPayment
import io.github.patrikstar.plaza.feature.banking.api.IncomingPayments
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPayment
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPaymentsSource
import io.github.patrikstar.plaza.feature.chat.contract.PersonResponse
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.domain.Message
import io.github.patrikstar.plaza.feature.chat.domain.MessageAuthor
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.TimeZone

/** The whole data layer on one in-memory database, with a hand-driven clock and server. */
internal class ChatFixture {
    val database = inMemoryDatabase()
    val dao = database.chatDao()
    val clock = FakeClock()
    val server = FakeChatServer(clock)
    val currentUser = FakeCurrentUser()
    val isConnected = MutableStateFlow(true)

    private var ids = 0
    private val transactions = database.transactions()
    val typing = TypingPeople()

    val sync = ChatSync(dao, transactions, server, currentUser, typing)
    val live = LiveUpdates(server, sync, dao, typing)
    val outbox = OutboxSender(dao, transactions, server, isConnected, currentUser)
    val moneyCards = MoneyCards(FakePayments, FakePayments, dao, transactions, clock)
    val repository = RoomChatRepository(
        dao, transactions, typing, server, sync, live, currentUser, clock, { TimeZone.UTC }, { "id-${++ids}" },
    )

    suspend fun addPerson(person: PersonResponse = FakeChatServer.DANYLO): ConversationId =
        repository.addPerson(person.email).getOrThrow()

    /** Danylo writes, and the message gets here. */
    suspend fun receive(id: ConversationId, messageId: String, text: String, replyToId: String? = null) {
        server.put(id.value, FakeChatServer.DANYLO.id, messageId, text, replyToId)
        syncAll()
    }

    suspend fun syncAll() = sync.syncAll(FakeChatServer.ME)

    suspend fun messages(id: ConversationId): List<Message> =
        repository.messagesPage(id, after = null, limit = 100).getOrThrow().messages
}

internal class FakeCurrentUser : CurrentUser {
    override val id = MutableStateFlow<String?>(FakeChatServer.ME)
}

internal val offline = AppError(ClientErrorCodes.NO_CONNECTION)

internal val Message.status: MessageStatus? get() = (author as? MessageAuthor.Me)?.status

internal class FakeClock(var time: Instant = Instant.parse("2026-12-21T12:00:00Z")) : Clock {
    override fun now(): Instant = time

    operator fun plusAssign(duration: Duration) {
        time += duration
    }
}

/** The tests hand the payments over themselves. */
private object FakePayments : ReferencedPaymentsSource, IncomingPayments {
    override fun observePayments(referencePrefix: String): Flow<List<ReferencedPayment>> = emptyFlow()

    override suspend fun receive(payment: IncomingPayment): Boolean = true

    override fun observeReceived(idPrefix: String): Flow<Set<String>> = emptyFlow()
}
