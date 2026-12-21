package io.github.patrikstar.plaza.feature.banking.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow

/** Every query of Banking. Flows emit again whenever a table they read changes. */
@Dao
public interface BankingDao {

    @Query("SELECT COUNT(*) FROM banking_demo_seed")
    public suspend fun seedCount(): Int

    /** Adds the demo data once: a second call, or two first calls at once, write nothing. */
    @Transaction
    public suspend fun seedIfEmpty(
        accounts: List<BankingAccountEntity>,
        cards: List<BankingCardEntity>,
        transactions: List<BankingTransactionEntity>,
        recipients: List<BankingRecipientEntity>,
    ) {
        if (insertSeedMarker(BankingDemoSeedEntity()) == -1L) return
        insertAccounts(accounts)
        insertCards(cards)
        insertTransactions(transactions)
        insertRecipients(recipients)
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public suspend fun insertSeedMarker(seed: BankingDemoSeedEntity): Long

    @Insert
    public suspend fun insertAccounts(accounts: List<BankingAccountEntity>)

    @Insert
    public suspend fun insertCards(cards: List<BankingCardEntity>)

    @Insert
    public suspend fun insertTransactions(transactions: List<BankingTransactionEntity>)

    @Insert
    public suspend fun insertRecipients(recipients: List<BankingRecipientEntity>)

    @Query(
        """
        SELECT a.*, COALESCE((SELECT SUM(t.amount_minor) FROM banking_transaction t WHERE t.account_id = a.id), 0)
            AS balance_minor
        FROM banking_account a
        ORDER BY a.position, a.id
        """,
    )
    public fun observeAccounts(): Flow<List<AccountWithBalance>>

    @Query("SELECT * FROM banking_account WHERE id = :id")
    public suspend fun account(id: String): BankingAccountEntity?

    @Query("SELECT COALESCE(SUM(amount_minor), 0) FROM banking_transaction WHERE account_id = :accountId")
    public suspend fun balance(accountId: String): Long

    @Query("SELECT * FROM banking_card ORDER BY position, id")
    public fun observeCards(): Flow<List<BankingCardEntity>>

    @Query("SELECT * FROM banking_card WHERE id = :id")
    public fun observeCard(id: String): Flow<BankingCardEntity?>

    @Query("SELECT id, number FROM banking_card")
    public suspend fun cardNumbers(): List<CardNumberRow>

    @Query("UPDATE banking_card SET is_frozen = :isFrozen WHERE id = :id")
    public suspend fun setFrozen(id: String, isFrozen: Boolean): Int

    /**
     * One page of an account's history, newest first, after the cursor `(beforeOccurredAt, beforeId)` (keyset
     * paging: no OFFSET, so a page costs the same at any depth and a new transaction doesn't shift the next page).
     * [direction]: `0` all, `1` money in, `-1` money out. The other conditions are optional: [text] (folded like
     * `search_text`, empty for any), the time from [fromOccurredAt] until [untilOccurredAt] (exclusive), and the amount
     * without its sign from [minAmount] to [maxAmount] (inclusive). `instr` and not `LIKE`: `%` and `_` in [text] are
     * plain characters.
     */
    @Query(
        """
        SELECT t.*, p.status AS payment_status FROM banking_transaction t
        LEFT JOIN banking_payment p ON p.id = t.payment_id
        WHERE t.account_id = :accountId
          AND (:direction = 0 OR (:direction > 0 AND t.amount_minor > 0) OR (:direction < 0 AND t.amount_minor < 0))
          AND (:text = '' OR instr(t.search_text, :text) > 0)
          AND (:fromOccurredAt IS NULL OR t.occurred_at >= :fromOccurredAt)
          AND (:untilOccurredAt IS NULL OR t.occurred_at < :untilOccurredAt)
          AND (:minAmount IS NULL OR ABS(t.amount_minor) >= :minAmount)
          AND (:maxAmount IS NULL OR ABS(t.amount_minor) <= :maxAmount)
          AND (:beforeOccurredAt IS NULL
               OR t.occurred_at < :beforeOccurredAt
               OR (t.occurred_at = :beforeOccurredAt AND t.id < :beforeId))
        ORDER BY t.occurred_at DESC, t.id DESC
        LIMIT :limit
        """,
    )
    public suspend fun transactionsPage(
        accountId: String,
        direction: Int,
        text: String,
        fromOccurredAt: Long?,
        untilOccurredAt: Long?,
        minAmount: Long?,
        maxAmount: Long?,
        beforeOccurredAt: Long?,
        beforeId: String?,
        limit: Int,
    ): List<TransactionRow>

    /**
     * Changes whenever the account's history does, a payment's status included: the signal to reload its pages.
     * The count of lines plus the count of its settled payments, so a payment that completes (no new line) counts.
     */
    @Query(
        """
        SELECT (SELECT COUNT(*) FROM banking_transaction WHERE account_id = :accountId)
             + (SELECT COUNT(*) FROM banking_payment WHERE account_id = :accountId AND status != 'pending')
        """,
    )
    public fun observeHistoryVersion(accountId: String): Flow<Int>

    @Query(
        """
        SELECT t.*, a.currency_code, a.currency_fraction_digits, c.number AS card_number
        FROM banking_transaction t
        JOIN banking_account a ON a.id = t.account_id
        JOIN banking_card c ON c.id = t.card_id
        WHERE t.kind = :kind AND t.occurred_at >= :fromOccurredAt AND t.occurred_at < :untilOccurredAt
        ORDER BY t.occurred_at DESC, t.id DESC
        """,
    )
    public fun observeCardPayments(
        kind: String,
        fromOccurredAt: Long,
        untilOccurredAt: Long,
    ): Flow<List<CardPaymentRow>>

    @Query("SELECT * FROM banking_transfer WHERE id = :id")
    public suspend fun transfer(id: String): BankingTransferEntity?

    @Insert
    public suspend fun insertTransfer(transfer: BankingTransferEntity)

    @Query("SELECT * FROM banking_recipient ORDER BY last_used_at DESC, id")
    public fun observeRecipients(): Flow<List<BankingRecipientEntity>>

    @Query("SELECT * FROM banking_recipient WHERE account_kind = :kind AND account_value = :value")
    public suspend fun recipient(kind: String, value: String): BankingRecipientEntity?

    @Query("UPDATE banking_recipient SET name = :name, last_used_at = :lastUsedAt WHERE id = :id")
    public suspend fun touchRecipient(id: String, name: String, lastUsedAt: Long)

    @Query(
        """
        SELECT p.*, a.currency_code, a.currency_fraction_digits FROM banking_payment p
        JOIN banking_account a ON a.id = p.account_id
        WHERE p.id = :id
        """,
    )
    public fun observePayment(id: String): Flow<PaymentRow?>

    @Query("SELECT * FROM banking_payment WHERE id = :id")
    public suspend fun payment(id: String): BankingPaymentEntity?

    @Query(
        """
        SELECT p.*, a.currency_code, a.currency_fraction_digits FROM banking_payment p
        JOIN banking_account a ON a.id = p.account_id
        WHERE substr(p.reference, 1, length(:prefix)) = :prefix
        ORDER BY p.sent_at, p.id
        """,
    )
    public fun observePaymentsByReference(prefix: String): Flow<List<PaymentRow>>

    @Query("SELECT id FROM banking_transaction WHERE kind = :kind AND substr(id, 1, length(:prefix)) = :prefix")
    public fun observeTransactionIds(kind: String, prefix: String): Flow<List<String>>

    @Query(
        """
        SELECT * FROM banking_account
        WHERE currency_code = :currencyCode AND currency_fraction_digits = :fractionDigits
        ORDER BY position, id LIMIT 1
        """,
    )
    public suspend fun firstAccountIn(currencyCode: String, fractionDigits: Int): BankingAccountEntity?

    /** `-1` when a line with this id is already there. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public suspend fun insertTransactionIfNew(transaction: BankingTransactionEntity): Long

    @Insert
    public suspend fun insertPayment(payment: BankingPaymentEntity)

    /** When the next pending payment settles; `null` when none is pending. Emits again on every change. */
    @Query("SELECT MIN(settles_at) FROM banking_payment WHERE status = 'pending'")
    public fun observeNextSettlement(): Flow<Long?>

    @Query("SELECT * FROM banking_payment WHERE status = 'pending' AND settles_at <= :now ORDER BY settles_at, id")
    public suspend fun duePayments(now: Long): List<BankingPaymentEntity>

    /** `0` when another call settled it first: the status is only ever set once. */
    @Query(
        """
        UPDATE banking_payment SET status = :status, rejection = :rejection, settled_at = :settledAt,
            needs_delivery = :needsDelivery
        WHERE id = :id AND status = 'pending'
        """,
    )
    public suspend fun settlePayment(
        id: String,
        status: String,
        rejection: String?,
        settledAt: Long,
        needsDelivery: Boolean,
    ): Int

    @Query("SELECT COUNT(*) FROM banking_payment WHERE needs_delivery = 1")
    public fun observeUndeliveredCount(): Flow<Int>

    @Query(
        """
        SELECT p.*, a.currency_code, a.currency_fraction_digits FROM banking_payment p
        JOIN banking_account a ON a.id = p.account_id
        WHERE p.needs_delivery = 1 ORDER BY p.settled_at, p.id
        """,
    )
    public suspend fun undeliveredPayments(): List<PaymentRow>

    @Query("UPDATE banking_payment SET needs_delivery = 0 WHERE id = :id")
    public suspend fun markDelivered(id: String)
}
