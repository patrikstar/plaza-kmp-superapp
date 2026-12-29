package io.github.patrikstar.plaza.feature.accounts.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

/** Every query of accounts and cards. Flows emit again whenever a table they read changes. */
@Dao
public interface AccountsDao {

    /** `null` until the first answer of the server is here. */
    @Query("SELECT version FROM accounts_sync")
    public suspend fun syncedVersion(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public suspend fun saveSync(sync: AccountsSyncEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public suspend fun insertNewAccounts(accounts: List<AccountEntity>)

    @Update
    public suspend fun updateAccounts(accounts: List<AccountEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public suspend fun insertNewCards(cards: List<CardEntity>)

    @Update
    public suspend fun updateCards(cards: List<CardEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public suspend fun insertNewTransactions(transactions: List<TransactionEntity>)

    @Update
    public suspend fun updateTransactions(transactions: List<TransactionEntity>)

    @Query("SELECT * FROM accounts_account WHERE closed_at IS NULL AND kind = :kind ORDER BY position, id")
    public fun observeAccounts(kind: String): Flow<List<AccountEntity>>

    /** Every line of the open accounts of this kind. */
    @Query(
        """
        SELECT t.account_id, t.occurred_at, t.amount_minor
        FROM accounts_transaction t JOIN accounts_account a ON a.id = t.account_id
        WHERE a.kind = :kind AND a.closed_at IS NULL
        """,
    )
    public fun observeMovements(kind: String): Flow<List<MovementRow>>

    @Query("SELECT * FROM accounts_account WHERE closed_at IS NOT NULL ORDER BY closed_at DESC, id")
    public fun observeClosedAccounts(): Flow<List<AccountEntity>>

    /** Also a closed one. */
    @Query("SELECT * FROM accounts_account WHERE id = :id")
    public suspend fun account(id: String): AccountEntity?

    /** Closed cards, and those of closed accounts, stay in the table: the history says which card paid. */
    @Query(
        """
        SELECT c.* FROM accounts_card c JOIN accounts_account a ON a.id = c.account_id
        WHERE a.closed_at IS NULL AND c.closed_at IS NULL ORDER BY c.position, c.id
        """,
    )
    public fun observeCards(): Flow<List<CardEntity>>

    @Query(
        """
        SELECT c.* FROM accounts_card c JOIN accounts_account a ON a.id = c.account_id
        WHERE c.id = :id AND a.closed_at IS NULL AND c.closed_at IS NULL
        """,
    )
    public fun observeCard(id: String): Flow<CardEntity?>

    @Query("SELECT id, number FROM accounts_card")
    public suspend fun cardNumbers(): List<CardNumberRow>

    @Query("SELECT * FROM accounts_transaction WHERE id = :id")
    public fun observeTransaction(id: String): Flow<TransactionEntity?>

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
        SELECT t.* FROM accounts_transaction t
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
    ): List<TransactionEntity>

    /**
     * Changes whenever the account's history does, a payment's status included: the signal to reload its pages.
     * The count of lines plus the count of its settled payments, so a payment that completes (no new line) counts.
     */
    @Query(
        """
        SELECT COUNT(*) + COUNT(CASE WHEN status != 'pending' THEN 1 END)
        FROM accounts_transaction WHERE account_id = :accountId
        """,
    )
    public fun observeHistoryVersion(accountId: String): Flow<Int>

    @Query(
        """
        SELECT t.*, a.currency_code, a.currency_fraction_digits, c.number AS card_number
        FROM accounts_transaction t
        JOIN accounts_account a ON a.id = t.account_id
        JOIN accounts_card c ON c.id = t.card_id
        WHERE t.kind = :kind AND t.occurred_at >= :fromOccurredAt AND t.occurred_at < :untilOccurredAt
        ORDER BY t.occurred_at DESC, t.id DESC
        """,
    )
    public fun observeCardPayments(
        kind: String,
        fromOccurredAt: Long,
        untilOccurredAt: Long,
    ): Flow<List<CardPaymentRow>>
}

/*
 * Insert or update. Not Room's `@Upsert`: it tells a conflict by the text of Android's SQLException, which host tests
 * don't have; and SQLite's own upsert needs API 30.
 */

public suspend fun AccountsDao.saveAccounts(accounts: List<AccountEntity>) {
    insertNewAccounts(accounts)
    updateAccounts(accounts)
}

public suspend fun AccountsDao.saveCards(cards: List<CardEntity>) {
    insertNewCards(cards)
    updateCards(cards)
}

public suspend fun AccountsDao.saveTransactions(transactions: List<TransactionEntity>) {
    insertNewTransactions(transactions)
    updateTransactions(transactions)
}
