package io.github.patrikstar.plaza.feature.banking.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

/** Every query of Banking. Flows emit again whenever a table they read changes. */
@Dao
public interface BankingDao {

    /** `null` until the first answer of the server is here. */
    @Query("SELECT version FROM banking_sync")
    public suspend fun syncedVersion(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public suspend fun saveSync(sync: BankingSyncEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public suspend fun insertNewAccounts(accounts: List<BankingAccountEntity>)

    @Update
    public suspend fun updateAccounts(accounts: List<BankingAccountEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public suspend fun insertNewCards(cards: List<BankingCardEntity>)

    @Update
    public suspend fun updateCards(cards: List<BankingCardEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public suspend fun insertNewPayment(payment: BankingPaymentEntity)

    @Update
    public suspend fun updatePayment(payment: BankingPaymentEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public suspend fun insertNewTransactions(transactions: List<BankingTransactionEntity>)

    @Update
    public suspend fun updateTransactions(transactions: List<BankingTransactionEntity>)

    @Query("DELETE FROM banking_recipient")
    public suspend fun deleteRecipients()

    @Insert
    public suspend fun insertRecipients(recipients: List<BankingRecipientEntity>)

    @Query("SELECT * FROM banking_account WHERE closed_at IS NULL ORDER BY position, id")
    public fun observeAccounts(): Flow<List<BankingAccountEntity>>

    @Query("SELECT * FROM banking_account WHERE closed_at IS NOT NULL ORDER BY closed_at DESC, id")
    public fun observeClosedAccounts(): Flow<List<BankingAccountEntity>>

    /** Also a closed one. */
    @Query("SELECT * FROM banking_account WHERE id = :id")
    public suspend fun account(id: String): BankingAccountEntity?

    /** Cards of closed accounts stay in the table: the history says which card paid. */
    @Query(
        """
        SELECT c.* FROM banking_card c JOIN banking_account a ON a.id = c.account_id
        WHERE a.closed_at IS NULL ORDER BY c.position, c.id
        """,
    )
    public fun observeCards(): Flow<List<BankingCardEntity>>

    @Query(
        """
        SELECT c.* FROM banking_card c JOIN banking_account a ON a.id = c.account_id
        WHERE c.id = :id AND a.closed_at IS NULL
        """,
    )
    public fun observeCard(id: String): Flow<BankingCardEntity?>

    @Query("SELECT id, number FROM banking_card")
    public suspend fun cardNumbers(): List<CardNumberRow>

    /**
     * One page of an account's history, newest first, after the cursor `(beforeOccurredAt, beforeId)` (keyset
     * paging: no OFFSET, so a page costs the same at any depth and a new transaction doesn't shift the next page).
     * [direction]: `0` all, `1` money in, `-1` money out. The other conditions are optional: [text] (folded like
     * `search_text`, empty for any), the time from [fromOccurredAt] until [untilOccurredAt] (exclusive), and the amount
     * without its sign from [minAmount] to [maxAmount] (inclusive). `instr` and not `LIKE`: `%` and `_` in [text] are
     * plain characters. [cardId] leaves only what that card paid.
     */
    @Query(
        """
        SELECT t.*, p.status AS payment_status FROM banking_transaction t
        LEFT JOIN banking_payment p ON p.id = t.payment_id
        WHERE t.account_id = :accountId
          AND (:direction = 0 OR (:direction > 0 AND t.amount_minor > 0) OR (:direction < 0 AND t.amount_minor < 0))
          AND (:cardId IS NULL OR t.card_id = :cardId)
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
        cardId: String?,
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

    @Query("SELECT * FROM banking_recipient ORDER BY last_used_at DESC, id")
    public fun observeRecipients(): Flow<List<BankingRecipientEntity>>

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

/*
 * Insert or update. Not Room's `@Upsert`: it tells a conflict by the text of Android's SQLException, which host tests
 * don't have; and SQLite's own upsert needs API 30.
 */

public suspend fun BankingDao.saveAccounts(accounts: List<BankingAccountEntity>) {
    insertNewAccounts(accounts)
    updateAccounts(accounts)
}

public suspend fun BankingDao.saveCards(cards: List<BankingCardEntity>) {
    insertNewCards(cards)
    updateCards(cards)
}

public suspend fun BankingDao.savePayment(payment: BankingPaymentEntity) {
    insertNewPayment(payment)
    updatePayment(payment)
}

public suspend fun BankingDao.saveTransactions(transactions: List<BankingTransactionEntity>) {
    insertNewTransactions(transactions)
    updateTransactions(transactions)
}
