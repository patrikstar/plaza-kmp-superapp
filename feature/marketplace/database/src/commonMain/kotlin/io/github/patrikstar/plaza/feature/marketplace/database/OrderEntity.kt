package io.github.patrikstar.plaza.feature.marketplace.database

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * Something I bought or sold, as the server last described it (ADR-050).
 *
 * @property status a stable key, like [endedBy].
 * @property createdAt epoch milliseconds, like [deadline].
 * @property parcel `null` when the two people meet (ADR-051).
 */
@Entity(tableName = "marketplace_order")
public data class OrderEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "listing_id") val listingId: String,
    val title: String,
    @ColumnInfo(name = "cover_photo_id") val coverPhotoId: String?,
    @ColumnInfo(name = "price_minor") val priceMinor: Long,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    @ColumnInfo(name = "is_mine_to_sell") val isMineToSell: Boolean,
    @ColumnInfo(name = "person_id") val personId: String,
    @ColumnInfo(name = "person_name") val personName: String,
    val status: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    val deadline: Long?,
    @ColumnInfo(name = "ended_by") val endedBy: String?,
    @Embedded(prefix = "parcel_") val parcel: ParcelColumns?,
)

/**
 * The parcel of an order.
 *
 * @property status a stable key.
 * @property acceptedAt epoch milliseconds, like the other times.
 */
public data class ParcelColumns(
    val number: String,
    val status: String,
    @ColumnInfo(name = "locker_id") val lockerId: String,
    val city: String,
    val address: String,
    @ColumnInfo(name = "accepted_at") val acceptedAt: Long?,
    @ColumnInfo(name = "sent_at") val sentAt: Long?,
    @ColumnInfo(name = "ready_at") val readyAt: Long?,
    @ColumnInfo(name = "collected_at") val collectedAt: Long?,
    @ColumnInfo(name = "collect_by") val collectBy: Long?,
)
