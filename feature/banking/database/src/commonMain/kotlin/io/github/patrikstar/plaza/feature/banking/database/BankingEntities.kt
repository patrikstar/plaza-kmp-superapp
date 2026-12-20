package io.github.patrikstar.plaza.feature.banking.database

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * A bank account in one currency (ADR-029). Its balance is never stored: it is the sum of its transactions, so it
 * can't drift from the history. [position] orders the list.
 */
@Entity(tableName = "banking_account")
public data class BankingAccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val iban: String,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    @ColumnInfo(name = "currency_fraction_digits") val currencyFractionDigits: Int,
    val position: Int,
)

/**
 * A payment card of an account. The money is simulated, and so is the card: its number, expiry and CVV are demo values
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
    val position: Int,
)

/**
 * One line of an account's ledger: positive money in, negative money out, in the account's currency. [kind] is a
 * stable key (`card_payment`, `income`, `transfer_in`, `transfer_out`). Both sides of a transfer point to their
 * [transferId]. History pages are read newest first by `(occurred_at, id)`, which the index covers.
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
            entity = BankingTransferEntity::class,
            parentColumns = ["id"],
            childColumns = ["transfer_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["account_id", "occurred_at", "id"]),
        Index(value = ["card_id"]),
        Index(value = ["transfer_id"]),
        Index(value = ["kind", "occurred_at"]),
    ],
)
public data class BankingTransactionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    val kind: String,
    val title: String,
    @ColumnInfo(name = "category_key") val categoryKey: String?,
    @ColumnInfo(name = "card_id") val cardId: String?,
    @ColumnInfo(name = "transfer_id") val transferId: String?,
    /** Epoch milliseconds (UTC): the device's time zone is applied when it is shown. */
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
)

/**
 * A transfer between my own accounts. [id] is the idempotency key the client made when the form opened: sending the
 * same transfer twice finds this row and writes nothing. A conversion keeps the rate it used.
 */
@Entity(
    tableName = "banking_transfer",
    foreignKeys = [
        ForeignKey(
            entity = BankingAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["from_account_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = BankingAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["to_account_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index(value = ["from_account_id"]), Index(value = ["to_account_id"])],
)
public data class BankingTransferEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "from_account_id") val fromAccountId: String,
    @ColumnInfo(name = "to_account_id") val toAccountId: String,
    @ColumnInfo(name = "debit_minor") val debitMinor: Long,
    @ColumnInfo(name = "credit_minor") val creditMinor: Long,
    @ColumnInfo(name = "rate_unscaled") val rateUnscaled: Long?,
    @ColumnInfo(name = "rate_scale") val rateScale: Int?,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
)

/** One row once the demo accounts are in: they are added once per install, like Split's demo groups. */
@Entity(tableName = "banking_demo_seed")
public data class BankingDemoSeedEntity(
    @PrimaryKey val id: Int = SINGLE_ROW_ID,
) {
    public companion object {
        public const val SINGLE_ROW_ID: Int = 1
    }
}

/** An account with the sum of its ledger. */
public data class AccountWithBalance(
    @Embedded val account: BankingAccountEntity,
    @ColumnInfo(name = "balance_minor") val balanceMinor: Long,
)

/** A card payment with the card's number, for other mini-apps. */
public data class CardPaymentRow(
    @Embedded val transaction: BankingTransactionEntity,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    @ColumnInfo(name = "currency_fraction_digits") val currencyFractionDigits: Int,
    @ColumnInfo(name = "card_number") val cardNumber: String,
)

/** A card's number by its id: history rows show the card's last digits. */
public data class CardNumberRow(
    val id: String,
    val number: String,
)
