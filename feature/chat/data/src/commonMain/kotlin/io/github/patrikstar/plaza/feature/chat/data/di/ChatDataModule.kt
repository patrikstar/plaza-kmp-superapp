package io.github.patrikstar.plaza.feature.chat.data.di

import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.feature.banking.api.IncomingPayment
import io.github.patrikstar.plaza.feature.banking.api.IncomingPayments
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPaymentsSource
import io.github.patrikstar.plaza.feature.chat.data.ChatBackground
import io.github.patrikstar.plaza.feature.chat.data.ChatRemote
import io.github.patrikstar.plaza.feature.chat.data.EventReceiver
import io.github.patrikstar.plaza.feature.chat.data.MoneyCards
import io.github.patrikstar.plaza.feature.chat.data.OutboxSender
import io.github.patrikstar.plaza.feature.chat.data.RoomChatRepository
import io.github.patrikstar.plaza.feature.chat.data.SimulatedPeople
import io.github.patrikstar.plaza.feature.chat.data.SplitGroupChats
import io.github.patrikstar.plaza.feature.chat.data.TypingPeople
import io.github.patrikstar.plaza.feature.chat.database.ChatDao
import io.github.patrikstar.plaza.feature.chat.domain.ChatRepository
import io.github.patrikstar.plaza.feature.chat.domain.DemoConnection
import io.github.patrikstar.plaza.feature.chat.domain.MessageId
import io.github.patrikstar.plaza.feature.chat.domain.PaymentReference
import io.github.patrikstar.plaza.feature.split.api.SplitMembersSource
import kotlin.time.Clock
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.datetime.TimeZoneContext
import org.koin.core.module.Module
import org.koin.dsl.binds
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/**
 * Needs `ChatDao` and `DatabaseTransactions` from the app database (`app:database`, ADR-027) and Split's
 * `SplitMembersSource` and Banking's `ReferencedPaymentsSource` and `IncomingPayments`. [ChatBackground] starts with the app:
 * messages left in the outbox go out without opening Chat.
 * With a server, its connection takes [SimulatedPeople]'s place here and nowhere else (ADR-031).
 */
public val chatDataModule: Module = module {
    single<TypingPeople>()
    single<SplitGroupChats> { create(::splitGroupChats) }
    single<SimulatedPeople> { create(::simulatedPeople) } binds arrayOf(ChatRemote::class, DemoConnection::class)
    single<ChatRepository> { create(::roomChatRepository) }
    single<ChatBackground>(createdAtStart = true) { create(::chatBackground) }
}

private fun splitGroupChats(
    source: SplitMembersSource,
    dao: ChatDao,
    transactions: DatabaseTransactions,
): SplitGroupChats = SplitGroupChats(source, dao, transactions, newId = ::randomId)

private fun simulatedPeople(dao: ChatDao, incoming: IncomingPayments): SimulatedPeople = SimulatedPeople(
    scope = appLongScope(),
    participants = dao::participantIds,
    pay = { payment ->
        incoming.receive(
            IncomingPayment(
                id = PaymentReference.PaidToMe(MessageId(payment.requestId)).value,
                senderName = dao.contactName(payment.senderId).orEmpty(),
                amount = payment.amount,
            ),
        )
    },
    newId = ::randomId,
)

/** The device's time zone is read on every use: it changes when the user travels. */
private fun roomChatRepository(
    dao: ChatDao,
    transactions: DatabaseTransactions,
    typing: TypingPeople,
    groupChats: SplitGroupChats,
): ChatRepository = RoomChatRepository(
    dao = dao,
    transactions = transactions,
    typing = typing,
    groupChats = groupChats,
    clock = Clock.System,
    timeZone = { TimeZoneContext.System.currentTimeZone() },
    newId = ::randomId,
)

private fun chatBackground(
    dao: ChatDao,
    transactions: DatabaseTransactions,
    remote: ChatRemote,
    typing: TypingPeople,
    groupChats: SplitGroupChats,
    payments: ReferencedPaymentsSource,
    incoming: IncomingPayments,
): ChatBackground = ChatBackground(
    outbox = OutboxSender(dao, transactions, remote, Clock.System),
    receiver = EventReceiver(dao, transactions, remote, typing, Clock.System),
    groupChats = groupChats,
    moneyCards = MoneyCards(payments, incoming, dao, transactions, Clock.System),
).apply { start(appLongScope()) }

/** Never cancelled: lives as long as the app, on a background dispatcher. */
private fun appLongScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/** Random UUIDs (ADR-027): made offline, and the server can keep them. */
private fun randomId(): String = Uuid.random().toString()
