package io.github.patrikstar.plaza.feature.split.database

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

/**
 * Every query of Split. Flows emit again whenever a table they read changes. A read-modify-write runs inside
 * `DatabaseTransactions.write`, so the "next position" queries can't hand out the same value twice.
 */
@Dao
public interface SplitDao {

    @Transaction
    @Query("SELECT * FROM split_group ORDER BY position DESC")
    public fun observeGroups(): Flow<List<GroupWithChildren>>

    @Transaction
    @Query("SELECT * FROM split_group WHERE id = :id")
    public fun observeGroup(id: String): Flow<GroupWithChildren?>

    @Transaction
    @Query("SELECT * FROM split_group WHERE id = :id")
    public suspend fun group(id: String): GroupWithChildren?

    @Query("SELECT COALESCE(MAX(position), 0) + 1 FROM split_group")
    public suspend fun nextGroupPosition(): Long

    @Query("SELECT COALESCE(MAX(position), 0) + 1 FROM split_member WHERE group_id = :groupId")
    public suspend fun nextMemberPosition(groupId: String): Int

    @Query("SELECT COALESCE(MAX(position), 0) + 1 FROM split_expense WHERE group_id = :groupId")
    public suspend fun nextExpensePosition(groupId: String): Long

    @Query("SELECT COALESCE(MAX(position), 0) + 1 FROM split_settlement WHERE group_id = :groupId")
    public suspend fun nextSettlementPosition(groupId: String): Long

    @Query("SELECT EXISTS(SELECT 1 FROM split_expense WHERE bank_payment_id = :bankPaymentId)")
    public suspend fun hasExpenseOf(bankPaymentId: String): Boolean

    /** The expenses made from a payment of the bank, and where they are. */
    @Query(
        """
        SELECT e.bank_payment_id, e.id AS expense_id, g.id AS group_id, g.name AS group_name
        FROM split_expense e JOIN split_group g ON g.id = e.group_id
        WHERE e.bank_payment_id IS NOT NULL
        """,
    )
    public fun observeBankPayments(): Flow<List<BankPaymentRow>>

    /** A debt paid through the bank has the payment's id; one recorded by hand has an id of its own, which no payment has. */
    @Query("SELECT id FROM split_settlement")
    public fun observeSettlementIds(): Flow<List<String>>

    @Insert
    public suspend fun insertGroup(group: SplitGroupEntity)

    @Insert
    public suspend fun insertMembers(members: List<SplitMemberEntity>)

    @Update
    public suspend fun updateMember(member: SplitMemberEntity): Int

    @Insert
    public suspend fun insertExpense(expense: SplitExpenseEntity)

    @Update
    public suspend fun updateExpense(expense: SplitExpenseEntity): Int

    @Query("DELETE FROM split_expense WHERE group_id = :groupId AND id = :id")
    public suspend fun deleteExpense(groupId: String, id: String): Int

    @Insert
    public suspend fun insertParticipants(participants: List<SplitParticipantEntity>)

    @Query("DELETE FROM split_expense_participant WHERE expense_id = :expenseId")
    public suspend fun deleteParticipants(expenseId: String): Int

    /** Writes the expense's participants anew: the split may have changed kind, people or values. */
    @Transaction
    public suspend fun replaceParticipants(expenseId: String, participants: List<SplitParticipantEntity>) {
        deleteParticipants(expenseId)
        insertParticipants(participants)
    }

    @Insert
    public suspend fun insertSettlement(settlement: SplitSettlementEntity)

    @Insert
    public suspend fun enqueue(entries: List<SplitOutboxEntity>)

    @Query("SELECT COUNT(*) FROM split_outbox")
    public fun observeOutboxSize(): Flow<Int>

    @Query("SELECT * FROM split_outbox ORDER BY position LIMIT 1")
    public suspend fun nextOutgoing(): SplitOutboxEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM split_outbox WHERE group_id = :groupId)")
    public suspend fun hasUnsentChanges(groupId: String): Boolean

    /** A later change or deletion of the same expense is waiting, too. */
    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM split_outbox
            WHERE item_id = :expenseId AND position > :position AND kind IN ('expense', 'expense_deletion')
        )
        """,
    )
    public suspend fun hasLaterExpenseChange(expenseId: String, position: Long): Boolean

    @Query("DELETE FROM split_outbox WHERE position = :position")
    public suspend fun dequeue(position: Long): Int

    /** Without those the server may not know yet. */
    @Query("SELECT id FROM split_group WHERE NOT EXISTS(SELECT 1 FROM split_outbox WHERE group_id = split_group.id)")
    public suspend fun sentGroupIds(): List<String>

    @Query("DELETE FROM split_group WHERE id = :id")
    public suspend fun deleteGroup(id: String): Int

    /** Only when it has moved, so that nobody who observes the groups hears of nothing. */
    @Query("UPDATE split_group SET position = :position WHERE id = :id AND position != :position")
    public suspend fun moveGroup(id: String, position: Long): Int

    @Update
    public suspend fun updateGroup(group: SplitGroupEntity): Int

    @Query("UPDATE split_group SET synced_version = 0 WHERE id = :id")
    public suspend fun forgetVersion(id: String): Int

    @Query("DELETE FROM split_member WHERE group_id = :groupId")
    public suspend fun deleteMembers(groupId: String): Int

    @Query("DELETE FROM split_expense WHERE group_id = :groupId")
    public suspend fun deleteExpenses(groupId: String): Int

    /** Another device may have made a new expense from the payment of a deleted one. */
    @Query(
        "UPDATE split_expense SET bank_payment_id = NULL WHERE bank_payment_id = :bankPaymentId AND id != :expenseId",
    )
    public suspend fun releaseBankPayment(bankPaymentId: String, expenseId: String): Int

    @Query("DELETE FROM split_settlement WHERE group_id = :groupId")
    public suspend fun deleteSettlements(groupId: String): Int

    @Query("DELETE FROM split_settlement WHERE group_id = :groupId AND id = :id")
    public suspend fun deleteSettlement(groupId: String, id: String): Int

    @Update
    public suspend fun updateSettlement(settlement: SplitSettlementEntity): Int
}

public data class BankPaymentRow(
    @ColumnInfo(name = "bank_payment_id") val bankPaymentId: String,
    @ColumnInfo(name = "expense_id") val expenseId: String,
    @ColumnInfo(name = "group_id") val groupId: String,
    @ColumnInfo(name = "group_name") val groupName: String,
)

// Insert or update. Not Room's `@Upsert`: it tells a conflict by the text of Android's SQLException, which host tests
// don't have. Not REPLACE either: it deletes the row first, and with it everything that refers to it.

public suspend fun SplitDao.saveMembers(members: List<SplitMemberEntity>): Unit =
    members.forEach { if (updateMember(it) == 0) insertMembers(listOf(it)) }

public suspend fun SplitDao.saveExpense(expense: SplitExpenseEntity) {
    if (updateExpense(expense) == 0) insertExpense(expense)
}

public suspend fun SplitDao.saveSettlements(settlements: List<SplitSettlementEntity>): Unit =
    settlements.forEach { if (updateSettlement(it) == 0) insertSettlement(it) }
