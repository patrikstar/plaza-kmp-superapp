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
    ) {
        if (insertSeedMarker(BankingDemoSeedEntity()) == -1L) return
        insertAccounts(accounts)
        insertCards(cards)
        insertTransactions(transactions)
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public suspend fun insertSeedMarker(seed: BankingDemoSeedEntity): Long

    @Insert
    public suspend fun insertAccounts(accounts: List<BankingAccountEntity>)

    @Insert
    public suspend fun insertCards(cards: List<BankingCardEntity>)

    @Insert
    public suspend fun insertTransactions(transactions: List<BankingTransactionEntity>)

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
     * [direction]: `0` all, `1` money in, `-1` money out.
     */
    @Query(
        """
        SELECT * FROM banking_transaction
        WHERE account_id = :accountId
          AND (:direction = 0 OR (:direction > 0 AND amount_minor > 0) OR (:direction < 0 AND amount_minor < 0))
          AND (:beforeOccurredAt IS NULL
               OR occurred_at < :beforeOccurredAt
               OR (occurred_at = :beforeOccurredAt AND id < :beforeId))
        ORDER BY occurred_at DESC, id DESC
        LIMIT :limit
        """,
    )
    public suspend fun transactionsPage(
        accountId: String,
        direction: Int,
        beforeOccurredAt: Long?,
        beforeId: String?,
        limit: Int,
    ): List<BankingTransactionEntity>

    /** Changes whenever the account's history does: the signal to reload its pages. */
    @Query("SELECT COUNT(*) FROM banking_transaction WHERE account_id = :accountId")
    public fun observeTransactionCount(accountId: String): Flow<Int>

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
}
