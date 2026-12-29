package io.github.patrikstar.plaza.feature.accounts.database

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * A bank account in one currency (ADR-029), as the server last described it, like everything here (ADR-036).
 * [balanceMinor] is the server's sum of all transactions: a history still on its way must not show another one.
 * [position] orders the list. [kind] is a stable key (`current`, `savings`); savings have [rateBasisPoints], what they earn a year in
 * hundredths of a percent (ADR-055).
 */
@Entity(tableName = "accounts_account")
public data class AccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val iban: String,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    @ColumnInfo(name = "currency_fraction_digits") val currencyFractionDigits: Int,
    @ColumnInfo(name = "balance_minor") val balanceMinor: Long,
    @ColumnInfo(name = "closed_at") val closedAt: Long?,
    val position: Int,
    val kind: String,
    @ColumnInfo(name = "rate_basis_points") val rateBasisPoints: Int?,
)

/**
 * A payment card of an account. The money is simulated, and so is the card: its number, expiry and CVV are made up, and
 * stored in plain text (a real app never keeps a CVV). [network] is a stable key (`visa`, `mastercard`). A card that is closed
 * on its own has [closedAt]; one that went with its account doesn't.
 */
@Entity(
    tableName = "accounts_card",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index(value = ["account_id"])],
)
public data class CardEntity(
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
    @ColumnInfo(name = "closed_at") val closedAt: Long?,
    val position: Int,
)

/**
 * One line of an account's ledger: positive money in, negative money out, in the account's currency. [kind] is a
 * stable key (`welcome_bonus`, `transfer_in`, `transfer_out`, `payment_out`, `payment_in`, `refund`, `interest`, `income`,
 * `card_payment`). A payment to another person and its refund have its [paymentId] and [status] (`pending`, `completed`,
 * `rejected`); the payment itself is Transfers' (ADR-047), so there is no foreign key. History pages are read newest
 * first by `(occurred_at, id)`, which the index covers.
 */
@Entity(
    tableName = "accounts_transaction",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["card_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["account_id", "occurred_at", "id"]),
        Index(value = ["card_id"]),
        Index(value = ["kind", "occurred_at"]),
    ],
)
public data class TransactionEntity(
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
    val status: String? = null,
)

/** One row once the server has been asked; the next request asks for what changed after [version]. */
@Entity(tableName = "accounts_sync")
public data class AccountsSyncEntity(
    val version: Long,
    @PrimaryKey val id: Int = SINGLE_ROW_ID,
) {
    public companion object {
        public const val SINGLE_ROW_ID: Int = 1
    }
}

/** A card payment with the card's number, for other mini-apps. */
public data class CardPaymentRow(
    @Embedded val transaction: TransactionEntity,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    @ColumnInfo(name = "currency_fraction_digits") val currencyFractionDigits: Int,
    @ColumnInfo(name = "card_number") val cardNumber: String,
)

/** When and how much moved on an account. */
public data class MovementRow(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
)

/** A card's number by its id: history rows show the card's last digits. */
public data class CardNumberRow(
    val id: String,
    val number: String,
)
