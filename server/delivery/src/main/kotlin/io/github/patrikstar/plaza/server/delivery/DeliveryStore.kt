package io.github.patrikstar.plaza.server.delivery

import io.github.patrikstar.plaza.server.common.Locker
import io.github.patrikstar.plaza.server.common.Parcel
import io.github.patrikstar.plaza.server.common.ParcelStatus
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.LikePattern
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.plus
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/**
 * Knows nothing about people: whoever sends it knows whose it is.
 *
 * @property movesAt when it goes on by itself; `null` while somebody has to do something, and at the end.
 * @property isToldAbout whether its sender knows where it is.
 */
internal data class ParcelRecord(
    val id: UUID,
    val number: String,
    val lockerId: String,
    val status: ParcelStatus,
    val acceptedAt: Long? = null,
    val sentAt: Long? = null,
    val readyAt: Long? = null,
    val collectedAt: Long? = null,
    val movesAt: Long? = null,
    val isToldAbout: Boolean = true,
)

internal class DeliveryStore(private val database: Database) {
    /** Runs [block] as one transaction, on the IO dispatcher: JDBC blocks its thread. */
    suspend fun <R> transaction(block: DeliveryRecords.() -> R): R = withContext(Dispatchers.IO) {
        transaction(database) { DeliveryRecords.block() }
    }
}

/** Works inside a transaction only. The tables are created by `db/migration`, not from these objects. */
internal object DeliveryRecords {

    fun lockers(words: List<String>, limit: Int): List<Locker> {
        val found = Lockers.selectAll()
        // As text a person typed: `%` and `_` in it are ordinary characters.
        words.forEach { word ->
            found.andWhere {
                Lockers.searchText like
                    (LikePattern("%", LIKE_ESCAPE) + LikePattern.ofLiteral(word, LIKE_ESCAPE) + "%")
            }
        }
        return found.orderBy(Lockers.city).orderBy(Lockers.id).limit(limit).map { it.toLocker() }
    }

    fun hasLocker(id: String): Boolean = !Lockers.selectAll().where { Lockers.id eq id }.empty()

    fun add(parcel: ParcelRecord) {
        Parcels.insert {
            it[id] = parcel.id
            it[number] = parcel.number
            it[lockerId] = parcel.lockerId
            it.set(parcel)
        }
    }

    /** Nobody else can change it until the transaction ends. */
    fun lock(id: UUID): ParcelRecord? =
        Parcels.selectAll().where { Parcels.id eq id }.forUpdate().singleOrNull()?.toParcel()

    /** Only how far it is: where it goes never changes. */
    fun update(parcel: ParcelRecord) {
        Parcels.update({ Parcels.id eq parcel.id }) { it.set(parcel) }
    }

    fun parcels(ids: List<UUID>): Map<UUID, Parcel> = (Parcels innerJoin Lockers).selectAll()
        .where { Parcels.id inList ids }
        .associate { row ->
            val parcel = row.toParcel()
            parcel.id to Parcel(
                number = parcel.number,
                status = parcel.status,
                locker = row.toLocker(),
                acceptedAt = parcel.acceptedAt,
                sentAt = parcel.sentAt,
                readyAt = parcel.readyAt,
                collectedAt = parcel.collectedAt,
                collectBy = parcel.movesAt.takeIf { parcel.status == ParcelStatus.Ready },
            )
        }

    fun due(now: Long): List<UUID> =
        Parcels.select(Parcels.id).where { Parcels.movesAt lessEq now }.orderBy(Parcels.movesAt).map { it[Parcels.id] }

    fun news(limit: Int): List<ParcelRecord> =
        Parcels.selectAll().where { Parcels.isToldAbout eq false }.limit(limit).map { it.toParcel() }

    fun setToldAbout(id: UUID, status: ParcelStatus) {
        Parcels.update({ (Parcels.id eq id) and (Parcels.status eq status.key) }) { it[isToldAbout] = true }
    }

    private fun UpdateBuilder<*>.set(parcel: ParcelRecord) {
        this[Parcels.status] = parcel.status.key
        this[Parcels.acceptedAt] = parcel.acceptedAt
        this[Parcels.sentAt] = parcel.sentAt
        this[Parcels.readyAt] = parcel.readyAt
        this[Parcels.collectedAt] = parcel.collectedAt
        this[Parcels.movesAt] = parcel.movesAt
        this[Parcels.isToldAbout] = parcel.isToldAbout
    }

    private fun ResultRow.toLocker() = Locker(this[Lockers.id], this[Lockers.city], this[Lockers.address])

    private fun ResultRow.toParcel() = ParcelRecord(
        id = this[Parcels.id],
        number = this[Parcels.number],
        lockerId = this[Parcels.lockerId],
        status = ParcelStatus.entries.first { it.key == this[Parcels.status] },
        acceptedAt = this[Parcels.acceptedAt],
        sentAt = this[Parcels.sentAt],
        readyAt = this[Parcels.readyAt],
        collectedAt = this[Parcels.collectedAt],
        movesAt = this[Parcels.movesAt],
        isToldAbout = this[Parcels.isToldAbout],
    )
}

/** Both parts of a pattern need the same one to be joined. */
private const val LIKE_ESCAPE = '\\'

private object Lockers : Table("delivery_locker") {
    val id = text("id")
    val city = text("city")
    val address = text("address")
    val searchText = text("search_text")
}

private object Parcels : Table("delivery_parcel") {
    val id = javaUUID("id")
    val number = text("number")
    val lockerId = text("locker_id").references(Lockers.id)
    val status = text("status")
    val acceptedAt = long("accepted_at").nullable()
    val sentAt = long("sent_at").nullable()
    val readyAt = long("ready_at").nullable()
    val collectedAt = long("collected_at").nullable()
    val movesAt = long("moves_at").nullable()
    val isToldAbout = bool("is_told_about")
}
