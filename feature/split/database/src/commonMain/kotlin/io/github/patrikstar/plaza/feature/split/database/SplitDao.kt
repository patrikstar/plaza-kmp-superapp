package io.github.patrikstar.plaza.feature.split.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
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

    /** `-1` when the demo groups were already added. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public suspend fun insertDemoSeed(seed: SplitDemoSeedEntity): Long

    @Query("SELECT EXISTS(SELECT 1 FROM split_demo_seed)")
    public suspend fun hasDemoSeed(): Boolean
}
