package io.github.patrikstar.plaza.feature.marketplace.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index

/**
 * A listing in one of the [list]s this device keeps, as the server last described it (ADR-050). One that is mine may be in
 * both, and each list is replaced without touching the other.
 *
 * @property list a stable key, one of [Lists].
 * @property category a stable key, like [condition] and [status]; a newer server may send one this app doesn't know.
 */
@Entity(
    tableName = "marketplace_listing",
    primaryKeys = ["list", "id"],
    indices = [Index(value = ["list", "published_at", "id"])],
)
public data class ListingEntity(
    val list: String,
    val id: String,
    val title: String,
    @ColumnInfo(name = "price_minor") val priceMinor: Long,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    val category: String,
    val condition: String,
    val city: String,
    @ColumnInfo(name = "cover_photo_id") val coverPhotoId: String,
    @ColumnInfo(name = "published_at") val publishedAt: Long,
    val status: String,
) {
    public object Lists {
        /** The newest of everybody's. */
        public const val FEED: String = "feed"
        public const val MINE: String = "mine"
    }
}
