package io.github.patrikstar.plaza.feature.split.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * A group (ADR-027). Ids are made by the client (UUIDs), so they stay the same after a restart and on the server. Every amount of the group is in its currency, in minor units. A higher [position] is newer: lists show
 * the newest first. The balance is not stored: it is computed from expenses and settlements, so it can't drift.
 *
 * [syncedVersion] is the server's version of the group that is here (ADR-053); 0: ask for all of it.
 */
@Entity(tableName = "split_group")
public data class SplitGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    @ColumnInfo(name = "currency_fraction_digits") val currencyFractionDigits: Int,
    val position: Long,
    @ColumnInfo(name = "synced_version", defaultValue = "0") val syncedVersion: Long = 0,
)

/**
 * A member of one group. I have another id in each of mine (ADR-053). Members are never deleted, only flagged [isRemoved]
 * (ADR-020). [position] keeps the order they joined in. [invitedBy] is another member, until the invitation is answered.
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
    @ColumnInfo(name = "has_account", defaultValue = "0") val hasAccount: Boolean = false,
    @ColumnInfo(name = "is_owner", defaultValue = "0") val isOwner: Boolean = false,
    @ColumnInfo(name = "invited_by") val invitedBy: String? = null,
)

/**
 * An expense. [splitKind] is one of [SplitKind]; the participants and what each of them carries are
 * [SplitParticipantEntity] rows. The payer must be a member of the same group (composite foreign key). A payment of the
 * bank ([bankPaymentId], ADR-054) is one expense at most. [changedBy] is the member who changed it last, if anybody has.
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
    indices = [
        Index(value = ["group_id", "paid_by"]),
        Index(value = ["bank_payment_id"], unique = true),
    ],
)
public data class SplitExpenseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "group_id") val groupId: String,
    val title: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    @ColumnInfo(name = "paid_by") val paidBy: String,
    @ColumnInfo(name = "split_kind") val splitKind: String,
    val position: Long,
    @ColumnInfo(name = "bank_payment_id") val bankPaymentId: String? = null,
    @ColumnInfo(name = "changed_by") val changedBy: String? = null,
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

/**
 * A payment between two members of the group (ADR-020); a higher [position] is newer. One that went through the bank
 * ([isBankPayment]) has the payment's id.
 */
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
    @ColumnInfo(name = "is_bank_payment", defaultValue = "0") val isBankPayment: Boolean = false,
)

/**
 * Something I did that the server doesn't know yet (ADR-053), sent in [position] order. Only what it was done to is here:
 * the rest is read when it is sent.
 *
 * @property kind one of [SplitOutboxKind].
 * @property itemId the group, member, expense or settlement.
 * @property changeId of an expense that was added or changed: the server ignores a change that it has already got.
 */
@Entity(
    tableName = "split_outbox",
    foreignKeys = [
        ForeignKey(
            entity = SplitGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["group_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["group_id"])],
)
public data class SplitOutboxEntity(
    @PrimaryKey(autoGenerate = true) val position: Long = 0,
    @ColumnInfo(name = "group_id") val groupId: String,
    val kind: String,
    @ColumnInfo(name = "item_id") val itemId: String,
    @ColumnInfo(name = "change_id") val changeId: String? = null,
)

/** Values of [SplitOutboxEntity.kind]: the codes are the format, never renamed. */
public object SplitOutboxKind {
    public const val GROUP: String = "group"
    public const val MEMBER: String = "member"

    /** Their shares stay with them. */
    public const val MEMBER_REMOVAL: String = "member_removal"

    /** The others take their shares over. */
    public const val MEMBER_REMOVAL_REDISTRIBUTED: String = "member_removal_redistributed"
    public const val EXPENSE: String = "expense"
    public const val EXPENSE_DELETION: String = "expense_deletion"
    public const val SETTLEMENT: String = "settlement"
    public const val SETTLEMENT_DELETION: String = "settlement_deletion"
}

/** How an expense is split, as stored in [SplitExpenseEntity.splitKind]: the codes are the format, never renamed. */
public object SplitKind {
    public const val EQUAL: String = "equal"
    public const val EXACT: String = "exact"
    public const val SHARES: String = "shares"
    public const val PERCENT: String = "percent"
}
