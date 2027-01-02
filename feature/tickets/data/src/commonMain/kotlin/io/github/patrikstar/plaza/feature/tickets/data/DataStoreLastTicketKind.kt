package io.github.patrikstar.plaza.feature.tickets.data

import androidx.datastore.core.DataStore
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.feature.tickets.domain.LastTicketKind
import io.github.patrikstar.plaza.feature.tickets.domain.TicketKind
import kotlinx.coroutines.flow.first
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/** A habit of whoever holds the phone and nothing about the account, so it outlives a sign-out. */
internal class DataStoreLastTicketKind(private val file: DataStore<StoredTicketKind>) : LastTicketKind {

    override suspend fun get(): TicketKind = when (file.data.first().kind) {
        StoredTicketKind.CINEMA -> TicketKind.Cinema
        else -> TicketKind.Trains
    }

    override suspend fun set(kind: TicketKind) {
        val stored = when (kind) {
            TicketKind.Trains -> StoredTicketKind.TRAINS
            TicketKind.Cinema -> StoredTicketKind.CINEMA
        }
        outcomeOf { file.updateData { it.copy(kind = stored) } }
    }
}

/** The file's schema (ADR-025): never renumber a field, and never give a number of [kind] to another one. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
internal data class StoredTicketKind(@ProtoNumber(1) val kind: Int = TRAINS) {
    companion object {
        const val TRAINS = 0
        const val CINEMA = 1
    }
}
