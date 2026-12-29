package io.github.patrikstar.plaza.feature.split.database

import androidx.room3.Embedded
import androidx.room3.Relation

/** An expense with its participants, in no particular order: sort by `position`. */
public data class ExpenseWithParticipants(
    @Embedded val expense: SplitExpenseEntity,
    @Relation(parentColumns = ["id"], entityColumns = ["expense_id"])
    val participants: List<SplitParticipantEntity>,
)

/** A whole group, read in one transaction. Children come in no particular order: sort by `position`. */
public data class GroupWithChildren(
    @Embedded val group: SplitGroupEntity,
    @Relation(parentColumns = ["id"], entityColumns = ["group_id"])
    val members: List<SplitMemberEntity>,
    @Relation(entity = SplitExpenseEntity::class, parentColumns = ["id"], entityColumns = ["group_id"])
    val expenses: List<ExpenseWithParticipants>,
    @Relation(parentColumns = ["id"], entityColumns = ["group_id"])
    val settlements: List<SplitSettlementEntity>,
    @Relation(parentColumns = ["id"], entityColumns = ["group_id"])
    val outbox: List<SplitOutboxEntity>,
)
