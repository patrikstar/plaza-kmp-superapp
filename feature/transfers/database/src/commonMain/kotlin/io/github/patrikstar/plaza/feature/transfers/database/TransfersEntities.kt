package io.github.patrikstar.plaza.feature.transfers.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * A payment to another person (ADR-030), as the server last described it, like everything here (ADR-036). [id] is the
 * idempotency key. [status] is a stable key (`pending`, `completed`, `rejected`). The recipient is copied: renaming or
 * forgetting a kept recipient doesn't change a payment. The account it came from is another feature's: no foreign key.
 *
 * @property accountKind `iban`, `card` or `person`, with [accountValue] (IBAN without spaces, the card's digits, or the
 *   user's id).
 * @property reference opaque to Transfers (a Split debt); [needsDelivery] while the mini-app it belongs to hasn't been
 *   told that the payment completed.
 */
@Entity(
    tableName = "transfers_payment",
    indices = [Index(value = ["needs_delivery"])],
)
public data class PaymentEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "recipient_name") val recipientName: String,
    @ColumnInfo(name = "account_kind") val accountKind: String,
    @ColumnInfo(name = "account_value") val accountValue: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    val status: String,
    val rejection: String?,
    val purpose: String?,
    val reference: String?,
    @ColumnInfo(name = "sent_at") val sentAt: Long,
    @ColumnInfo(name = "settled_at") val settledAt: Long?,
    @ColumnInfo(name = "needs_delivery") val needsDelivery: Boolean,
)

/**
 * Money between me and another user, sent or asked for (ADR-047). [kind] (`sent`, `request`) and [status] (`open`,
 * `completed`, `declined`, `cancelled`) are stable keys.
 */
@Entity(tableName = "transfers_person_transfer")
public data class PersonTransferEntity(
    @PrimaryKey val id: String,
    val kind: String,
    @ColumnInfo(name = "payer_id") val payerId: String,
    @ColumnInfo(name = "receiver_id") val receiverId: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    val status: String,
)

/** A recipient kept for next time; one per account ([accountKind], [accountValue]), renamed by the latest payment. */
@Entity(
    tableName = "transfers_recipient",
    indices = [Index(value = ["account_kind", "account_value"], unique = true), Index(value = ["last_used_at"])],
)
public data class RecipientEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "account_kind") val accountKind: String,
    @ColumnInfo(name = "account_value") val accountValue: String,
    @ColumnInfo(name = "last_used_at") val lastUsedAt: Long,
)

/** One row once the server has been asked; the next request asks for what changed after [version]. */
@Entity(tableName = "transfers_sync")
public data class TransfersSyncEntity(
    val version: Long,
    @PrimaryKey val id: Int = SINGLE_ROW_ID,
) {
    public companion object {
        public const val SINGLE_ROW_ID: Int = 1
    }
}
