package io.github.patrikstar.plaza.feature.banking.database

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * A bank account in one currency (ADR-029), as the server last described it, like everything here (ADR-036).
 * [balanceMinor] is the server's sum of all transactions: a history still on its way must not show another one.
 * [position] orders the list.
 */
@Entity(tableName = "banking_account")
public data class BankingAccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val iban: String,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    @ColumnInfo(name = "currency_fraction_digits") val currencyFractionDigits: Int,
    @ColumnInfo(name = "balance_minor") val balanceMinor: Long,
    @ColumnInfo(name = "closed_at") val closedAt: Long?,
    val position: Int,
)

/**
 * A payment card of an account. The money is simulated, and so is the card: its number, expiry and CVV are made up, and
 * stored in plain text (a real app never keeps a CVV). [network] is a stable key (`visa`, `mastercard`).
 */
@Entity(
    tableName = "banking_card",
    foreignKeys = [
        ForeignKey(
            entity = BankingAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index(value = ["account_id"])],
)
public data class BankingCardEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "account_id") val accountId: String,
    val network: String,
    val number: String,
    @ColumnInfo(name = "expiry_month") val expiryMonth: Int,
    @ColumnInfo(name = "expiry_year") val expiryYear: Int,
    val cvv: String,
    val holder: String,
    @ColumnInfo(name = "is_frozen") val isFrozen: Boolean,
    val name: String?,
    val position: Int,
)

/**
 * One line of an account's ledger: positive money in, negative money out, in the account's currency. [kind] is a
 * stable key (`welcome_bonus`, `transfer_in`, `transfer_out`, `payment_out`, `payment_in`, `refund`, `income`,
 * `card_payment`). A payment to another person and its refund point to their [paymentId]. History pages are read newest
 * first by `(occurred_at, id)`, which the index covers.
 */
@Entity(
    tableName = "banking_transaction",
    foreignKeys = [
        ForeignKey(
            entity = BankingAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = BankingCardEntity::class,
            parentColumns = ["id"],
            childColumns = ["card_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = BankingPaymentEntity::class,
            parentColumns = ["id"],
            childColumns = ["payment_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["account_id", "occurred_at", "id"]),
        Index(value = ["card_id"]),
        Index(value = ["payment_id"]),
        Index(value = ["kind", "occurred_at"]),
    ],
)
public data class BankingTransactionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    val kind: String,
    val title: String,
    /**
     * What the history search looks in: the title and a payment's purpose, already folded (case, accents) by the data
     * layer, because SQLite itself only ignores the case of ASCII letters.
     */
    @ColumnInfo(name = "search_text") val searchText: String,
    @ColumnInfo(name = "category_key") val categoryKey: String?,
    @ColumnInfo(name = "card_id") val cardId: String?,
    /** Epoch milliseconds (UTC): the device's time zone is applied when it is shown. */
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
    @ColumnInfo(name = "payment_id") val paymentId: String? = null,
)

/**
 * A payment to another person (ADR-030). [id] is the idempotency key. [status] is a stable key (`pending`,
 * `completed`, `rejected`).
 * The recipient is copied: renaming or forgetting a kept recipient doesn't change a payment.
 *
 * @property accountKind `iban` or `card`, with [accountValue] (IBAN without spaces, or the card's digits).
 * @property reference opaque to Banking (a Split debt); [needsDelivery] while the mini-app it belongs to hasn't been
 *   told that the payment completed.
 */
@Entity(
    tableName = "banking_payment",
    foreignKeys = [
        ForeignKey(
            entity = BankingAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["account_id"]),
        Index(value = ["needs_delivery"]),
    ],
)
public data class BankingPaymentEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "recipient_name") val recipientName: String,
    @ColumnInfo(name = "account_kind") val accountKind: String,
    @ColumnInfo(name = "account_value") val accountValue: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    val status: String,
    val rejection: String?,
    val purpose: String?,
    val reference: String?,
    @ColumnInfo(name = "sent_at") val sentAt: Long,
    @ColumnInfo(name = "settled_at") val settledAt: Long?,
    @ColumnInfo(name = "needs_delivery") val needsDelivery: Boolean,
)

/** A recipient kept for next time; one per account ([accountKind], [accountValue]), renamed by the latest payment. */
@Entity(
    tableName = "banking_recipient",
    indices = [Index(value = ["account_kind", "account_value"], unique = true), Index(value = ["last_used_at"])],
)
public data class BankingRecipientEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "account_kind") val accountKind: String,
    @ColumnInfo(name = "account_value") val accountValue: String,
    @ColumnInfo(name = "last_used_at") val lastUsedAt: Long,
)

/** One row once the server has been asked; the next request asks for what changed after [version]. */
@Entity(tableName = "banking_sync")
public data class BankingSyncEntity(
    val version: Long,
    @PrimaryKey val id: Int = SINGLE_ROW_ID,
) {
    public companion object {
        public const val SINGLE_ROW_ID: Int = 1
    }
}

/** A card payment with the card's number, for other mini-apps. */
public data class CardPaymentRow(
    @Embedded val transaction: BankingTransactionEntity,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    @ColumnInfo(name = "currency_fraction_digits") val currencyFractionDigits: Int,
    @ColumnInfo(name = "card_number") val cardNumber: String,
)

/** A history line with the status of its payment, if it belongs to one. */
public data class TransactionRow(
    @Embedded val transaction: BankingTransactionEntity,
    @ColumnInfo(name = "payment_status") val paymentStatus: String?,
)

/** A payment with its account's currency. */
public data class PaymentRow(
    @Embedded val payment: BankingPaymentEntity,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    @ColumnInfo(name = "currency_fraction_digits") val currencyFractionDigits: Int,
)

/** A card's number by its id: history rows show the card's last digits. */
public data class CardNumberRow(
    val id: String,
    val number: String,
)
