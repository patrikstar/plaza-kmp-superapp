package io.github.patrikstar.plaza.feature.subscriptions.database

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * A subscription as the server last described it (ADR-052).
 *
 * @property period a stable key, like [category]; a newer server may send one this app doesn't know.
 * @property firstOn ISO 8601.
 * @property serviceId no foreign key: the catalogue is loaded on its own, and may come later.
 */
@Entity(tableName = "subscriptions_subscription")
public data class SubscriptionEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    val period: String,
    @ColumnInfo(name = "first_on") val firstOn: String,
    val category: String,
    @ColumnInfo(name = "service_id") val serviceId: String?,
    @ColumnInfo(name = "card_id") val cardId: String?,
    @Embedded(prefix = "charge_") val charge: ChargeEntity?,
)

/** The last payment from a card. @property dueOn ISO 8601. */
public data class ChargeEntity(@ColumnInfo(name = "due_on") val dueOn: String, val status: String, val problem: String?)

/** A service of the catalogue. @property color as `#RRGGBB`. */
@Entity(tableName = "subscriptions_service")
public data class ServiceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val color: String,
)
