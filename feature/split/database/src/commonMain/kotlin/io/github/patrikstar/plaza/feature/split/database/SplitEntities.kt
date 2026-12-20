package io.github.patrikstar.plaza.feature.split.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * A group (ADR-027). Ids are made by the client (UUIDs), so they stay the same after a restart and, later, on the
 * server. Every amount of the group is in its currency, in minor units. A higher [position] is newer: lists show
 * the newest first. The balance is not stored: it is computed from expenses and settlements, so it can't drift.
 */
@Entity(tableName = "split_group")
public data class SplitGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    @ColumnInfo(name = "currency_fraction_digits") val currencyFractionDigits: Int,
    val position: Long,
)

/**
 * A member of one group. The key is the pair: the current user has the same id in every group. Members are never
 * deleted, only flagged [isRemoved] (ADR-020). [position] keeps the order they joined in.
 */
@Entity(
    tableName = "split_member",
    primaryKeys = ["group_id", "id"],
    foreignKeys = [
        ForeignKey(
            entity = SplitGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["group_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
public data class SplitMemberEntity(
    @ColumnInfo(name = "group_id") val groupId: String,
    val id: String,
    val name: String,
    @ColumnInfo(name = "is_me") val isMe: Boolean,
    @ColumnInfo(name = "is_removed") val isRemoved: Boolean,
    val position: Int,
)

/**
 * An expense. [splitKind] is one of [SplitKind]; the participants and what each of them carries are
 * [SplitParticipantEntity] rows. The payer must be a member of the same group (composite foreign key).
 */
@Entity(
    tableName = "split_expense",
    foreignKeys = [
        ForeignKey(
            entity = SplitGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["group_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SplitMemberEntity::class,
            parentColumns = ["group_id", "id"],
            childColumns = ["group_id", "paid_by"],
        ),
    ],
    indices = [Index(value = ["group_id", "paid_by"])],
)
public data class SplitExpenseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "group_id") val groupId: String,
    val title: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    @ColumnInfo(name = "paid_by") val paidBy: String,
    @ColumnInfo(name = "split_kind") val splitKind: String,
    val position: Long,
)

/**
 * One participant of an expense, in [position] order. [value] depends on the expense's [SplitKind]: `null` for an
 * equal split, the amount in minor units for exact, the number of shares, or basis points for a percentage.
 */
@Entity(
    tableName = "split_expense_participant",
    primaryKeys = ["expense_id", "member_id"],
    foreignKeys = [
        ForeignKey(
            entity = SplitExpenseEntity::class,
            parentColumns = ["id"],
            childColumns = ["expense_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
public data class SplitParticipantEntity(
    @ColumnInfo(name = "expense_id") val expenseId: String,
    @ColumnInfo(name = "member_id") val memberId: String,
    val position: Int,
    val value: Long?,
)

/** A payment between two members of the group (ADR-020); a higher [position] is newer. */
@Entity(
    tableName = "split_settlement",
    foreignKeys = [
        ForeignKey(
            entity = SplitGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["group_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SplitMemberEntity::class,
            parentColumns = ["group_id", "id"],
            childColumns = ["group_id", "from_member_id"],
        ),
        ForeignKey(
            entity = SplitMemberEntity::class,
            parentColumns = ["group_id", "id"],
            childColumns = ["group_id", "to_member_id"],
        ),
    ],
    indices = [
        Index(value = ["group_id", "from_member_id"]),
        Index(value = ["group_id", "to_member_id"]),
    ],
)
public data class SplitSettlementEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "group_id") val groupId: String,
    @ColumnInfo(name = "from_member_id") val fromMemberId: String,
    @ColumnInfo(name = "to_member_id") val toMemberId: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    val position: Long,
)

/**
 * One row once the demo groups were added: they are added once per install, so a group the user changed or that
 * a later version removes doesn't come back.
 */
@Entity(tableName = "split_demo_seed")
public data class SplitDemoSeedEntity(
    @PrimaryKey val id: Int = SINGLE_ROW_ID,
) {
    public companion object {
        public const val SINGLE_ROW_ID: Int = 1
    }
}

/** How an expense is split, as stored in [SplitExpenseEntity.splitKind]: the codes are the format, never renamed. */
public object SplitKind {
    public const val EQUAL: String = "equal"
    public const val EXACT: String = "exact"
    public const val SHARES: String = "shares"
    public const val PERCENT: String = "percent"
}
