package io.github.patrikstar.plaza.feature.tickets.database

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.PrimaryKey
import androidx.room3.Relation

/**
 * A city trains go to (ADR-056): a ticket shows its name without a connection.
 *
 * @property localNames a JSON object with a name for each language.
 */
@Entity(tableName = "tickets_city")
public data class CityEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "local_names") val localNames: String,
    @ColumnInfo(name = "time_zone") val timeZone: String,
)

/**
 * An order that is paid or refunded. One that is only held isn't kept: it is over in minutes, and no use without a connection.
 *
 * @property status a stable key; a newer server may send one this app doesn't know.
 * @property startsAt epoch milliseconds.
 */
@Entity(tableName = "tickets_order")
public data class TicketOrderEntity(
    @PrimaryKey val id: String,
    val status: String,
    @ColumnInfo(name = "event_id") val eventId: String,
    val title: String,
    @ColumnInfo(name = "starts_at") val startsAt: Long,
    @ColumnInfo(name = "time_zone") val timeZone: String,
    @ColumnInfo(name = "plan_id") val planId: String,
    @Embedded(prefix = "train_") val train: TrainColumns?,
    @Embedded(prefix = "film_") val film: FilmColumns?,
    @ColumnInfo(name = "total_minor") val totalMinor: Long,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
)

/** @property fromCity no foreign key, like [toCity]: the cities are loaded on their own, and may come later. */
public data class TrainColumns(
    val number: String,
    @ColumnInfo(name = "from_city") val fromCity: String,
    @ColumnInfo(name = "to_city") val toCity: String,
    @ColumnInfo(name = "arrives_at") val arrivesAt: Long,
)

/** A showing. @property localTitles a JSON object with a title for each language. */
public data class FilmColumns(
    val id: String,
    @ColumnInfo(name = "local_titles") val localTitles: String,
    val hall: String,
    @ColumnInfo(name = "ends_at") val endsAt: Long,
)

/** One seat of an order. @property position the server's order. @property code of its QR code. */
@Entity(
    tableName = "tickets_ticket",
    primaryKeys = ["order_id", "seat_id"],
    foreignKeys = [
        ForeignKey(
            entity = TicketOrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["order_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
public data class TicketEntity(
    @ColumnInfo(name = "order_id") val orderId: String,
    @ColumnInfo(name = "seat_id") val seatId: String,
    val position: Int,
    val section: String,
    val number: String,
    @ColumnInfo(name = "seat_class") val seatClass: String,
    @ColumnInfo(name = "price_minor") val priceMinor: Long,
    val code: String?,
    @ColumnInfo(name = "seat_row") val row: String?,
)

/** The tickets come in no particular order: sort by `position`. */
public data class OrderWithTickets(
    @Embedded val order: TicketOrderEntity,
    @Relation(parentColumns = ["id"], entityColumns = ["order_id"])
    val tickets: List<TicketEntity>,
)
