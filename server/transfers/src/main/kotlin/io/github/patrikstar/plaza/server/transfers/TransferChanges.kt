package io.github.patrikstar.plaza.server.transfers

import io.github.patrikstar.plaza.feature.transfers.contract.TransfersSignal
import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.LedgerWriter
import io.github.patrikstar.plaza.server.common.LiveConnections
import java.util.UUID
import kotlin.time.Duration
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

/** What a change of transfers works with; whoever it touches is locked until it is written. */
internal class TransferChange(
    val records: TransfersRecords,
    val ledger: LedgerWriter,
    private val people: Map<UUID, Person>,
) {
    var hasEvent: Boolean = false
        private set

    fun nextVersion(userId: UUID): Long = people.getValue(userId).nextVersion()

    /** Told to the rest of the server once the transaction is over: written with the transfer, or not at all. */
    fun addEvent(event: TransferEvent) {
        records.addEvent(event)
        hasEvent = true
    }
}

/** Writes a change of transfers together with the money it moves, and then tells the people it touched. */
internal class TransferChanges(
    private val store: TransfersStore,
    private val ledger: Ledger,
    private val live: LiveConnections,
    private val news: EventNews,
) {
    /** @param people everyone whose money or transfers may change in [block]. */
    suspend fun change(people: Set<UUID>, block: TransferChange.() -> Unit) {
        val done = store.transaction {
            // The ledger first, everywhere: two locks taken in different orders could wait for one another forever.
            val locked = mutableMapOf<UUID, Person>()
            var hasEvent = false
            val owners = ledger.change(people) {
                locked += lockPeople(people)
                hasEvent = TransferChange(this@transaction, this, locked).apply(block).hasEvent
            }
            val changed = locked.values.filter { it.isChanged }.onEach(::saveVersion).map { it.userId }
            Done(owners, changed, hasEvent)
        }
        // After the transaction: whoever hears of the change must find it. Also the user's other devices.
        ledger.announce(done.owners)
        done.people.forEach { live.send(it, TransfersSignal.CHANGED) }
        if (done.hasEvent) news.tell()
    }

    private class Done(val owners: Set<UUID>, val people: List<UUID>, val hasEvent: Boolean)
}

/** Wakes up whoever delivers [TransferEvent]s, so a chat shows a transfer at once and not at the next check. */
internal class EventNews {
    private val news = Channel<Unit>(Channel.CONFLATED)

    fun tell() {
        news.trySend(Unit)
    }

    /** Until there is something new, but no longer than [timeout]. */
    suspend fun await(timeout: Duration) {
        withTimeoutOrNull(timeout) { news.receive() }
    }
}
