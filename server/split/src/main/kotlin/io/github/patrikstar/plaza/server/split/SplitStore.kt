package io.github.patrikstar.plaza.server.split

import io.github.patrikstar.plaza.server.common.inTransaction
import java.util.UUID
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.Query
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

internal class SplitStore(private val database: Database) {
    /** See [inTransaction]. */
    suspend fun <R> transaction(block: SplitRecords.() -> R): R = database.inTransaction { SplitRecords.block() }
}

/** Works inside a transaction only. The tables are created by `db/migration`, not from these objects. */
internal object SplitRecords {

    /** Those that [userId] sees, the one they joined last first. */
    fun groupsOf(userId: UUID): List<GroupRecord> {
        val ids = Members.select(Members.groupId)
            .where { (Members.userId eq userId) and (Members.isRemoved eq false) }
            .map { it[Members.groupId] }
        return Groups.selectAll().where { Groups.id inList ids }.toGroups()
            .sortedByDescending { it.memberOf(userId)?.joinedAt }
    }

    /** Also those that they have left. */
    fun groupIdsWith(userId: UUID): List<UUID> =
        Members.select(Members.groupId).where { Members.userId eq userId }.map { it[Members.groupId] }

    fun findGroup(id: UUID): GroupRecord? = Groups.selectAll().where { Groups.id eq id }.toGroups().singleOrNull()

    /** Like [findGroup]; nobody else can change the group until the transaction ends. */
    fun lockGroup(id: UUID): GroupRecord? {
        // The members are read after the lock is there, not together with it: they may change while it is waited for.
        Groups.select(Groups.id).where { Groups.id eq id }.forUpdate().singleOrNull() ?: return null
        return findGroup(id)
    }

    /** `false` if there is a group with this id already. */
    fun addGroup(id: UUID, name: String, currencyCode: String, version: Long): Boolean = Groups.insertIgnore {
        it[Groups.id] = id
        it[Groups.name] = name
        it[Groups.currencyCode] = currencyCode
        it[Groups.version] = version
    }.insertedCount > 0

    fun updateVersion(id: UUID, version: Long) {
        Groups.update({ Groups.id eq id }) { it[Groups.version] = version }
    }

    fun deleteGroup(id: UUID) {
        // Whatever names a member goes first: the cascade would delete the members before it, and be refused.
        Expenses.deleteWhere { groupId eq id }
        Settlements.deleteWhere { groupId eq id }
        Invitations.deleteWhere { groupId eq id }
        deleteCodes(id)
        Groups.deleteWhere { Groups.id eq id }
    }

    /** `false` if there is a member with this id already, in any group. */
    fun addMember(groupId: UUID, member: MemberRecord): Boolean = Members.insertIgnore {
        it[id] = member.id
        it[Members.groupId] = groupId
        it.set(member)
    }.insertedCount > 0

    fun updateMember(member: MemberRecord) {
        Members.update({ Members.id eq member.id }) { it.set(member) }
    }

    /** Of [userId], the newest first. */
    fun invitationsOf(userId: UUID): List<InvitationRecord> = Invitations.selectAll()
        .where { Invitations.userId eq userId }
        .orderBy(Invitations.createdAt, SortOrder.DESC)
        .map { it.toInvitation() }

    fun findInvitation(id: UUID): InvitationRecord? =
        Invitations.selectAll().where { Invitations.id eq id }.singleOrNull()?.toInvitation()

    fun findGroups(ids: Collection<UUID>): List<GroupRecord> =
        Groups.selectAll().where { Groups.id inList ids }.toGroups()

    fun addInvitation(invitation: InvitationRecord) {
        Invitations.insert {
            it[id] = invitation.id
            it[groupId] = invitation.groupId
            it[memberId] = invitation.memberId
            it[userId] = invitation.userId
            it[invitedBy] = invitation.invitedBy
            it[createdAt] = invitation.createdAt
        }
    }

    fun deleteInvitation(id: UUID) {
        Invitations.deleteWhere { Invitations.id eq id }
    }

    fun findCode(hash: String): JoinCodeRecord? = JoinCodes.selectAll().where { JoinCodes.hash eq hash }
        .singleOrNull()
        ?.let {
            JoinCodeRecord(it[JoinCodes.hash], it[JoinCodes.groupId], it[JoinCodes.createdBy], it[JoinCodes.expiresAt])
        }

    fun addCode(code: JoinCodeRecord) {
        JoinCodes.insert {
            it[hash] = code.hash
            it[groupId] = code.groupId
            it[createdBy] = code.createdBy
            it[expiresAt] = code.expiresAt
        }
    }

    fun deleteCodes(groupId: UUID) {
        JoinCodes.deleteWhere { JoinCodes.groupId eq groupId }
    }

    /** Of any group. */
    fun deleteCodesExpiredAt(now: Long) {
        JoinCodes.deleteWhere { expiresAt lessEq now }
    }

    /** They have paid, shared or settled something that isn't deleted. */
    fun isInvolved(memberId: UUID): Boolean =
        Expenses.select(Expenses.id).where { (Expenses.paidBy eq memberId) and (Expenses.isDeleted eq false) }.any() ||
            expensesSharedBy(memberId).isNotEmpty() ||
            Settlements.select(Settlements.id)
                .where {
                    ((Settlements.from eq memberId) or (Settlements.to eq memberId)) and
                        (Settlements.isDeleted eq false)
                }
                .any()

    fun findExpense(id: UUID): ExpenseRecord? =
        Expenses.selectAll().where { Expenses.id eq id }.toExpenses().singleOrNull()

    /** Changed after version [after] and up to [upTo], deleted ones included, in the order they changed. */
    fun changedExpenses(groupId: UUID, after: Long, upTo: Long, limit: Int): List<ExpenseRecord> = Expenses.selectAll()
        .where { (Expenses.groupId eq groupId) and (Expenses.version greater after) and (Expenses.version lessEq upTo) }
        .orderBy(Expenses.version, SortOrder.ASC)
        .limit(limit)
        .toExpenses()

    /** Those that [memberId] shares in, without deleted ones. */
    fun expensesSharedBy(memberId: UUID): List<ExpenseRecord> {
        val ids = Participants.select(Participants.expenseId).where { Participants.memberId eq memberId }
            .map { it[Participants.expenseId] }
        return Expenses.selectAll().where { (Expenses.id inList ids) and (Expenses.isDeleted eq false) }
            .orderBy(Expenses.version, SortOrder.ASC)
            .toExpenses()
    }

    fun hasExpenseFrom(payment: BankPayment): Boolean = Expenses.select(Expenses.id)
        .where { (Expenses.bankPaymentUserId eq payment.userId) and (Expenses.bankPaymentId eq payment.id) }
        .any()

    /** `false` if there is an expense with this id already, or one from the same bank payment. */
    fun addExpense(expense: ExpenseRecord): Boolean {
        val isNew = Expenses.insertIgnore {
            it[id] = expense.id
            it[groupId] = expense.groupId
            it[position] = expense.position
            it.set(expense)
        }.insertedCount > 0
        if (isNew) addParticipants(expense)
        return isNew
    }

    fun updateExpense(expense: ExpenseRecord) {
        Expenses.update({ Expenses.id eq expense.id }) { it.set(expense) }
        Participants.deleteWhere { expenseId eq expense.id }
        addParticipants(expense)
    }

    fun hasChange(expenseId: UUID, changeId: UUID): Boolean = Changes.select(Changes.changeId)
        .where { (Changes.expenseId eq expenseId) and (Changes.changeId eq changeId) }
        .any()

    fun addChange(expenseId: UUID, changeId: UUID) {
        Changes.insert {
            it[Changes.expenseId] = expenseId
            it[Changes.changeId] = changeId
        }
    }

    fun findSettlement(id: UUID): SettlementRecord? =
        Settlements.selectAll().where { Settlements.id eq id }.singleOrNull()?.toSettlement()

    /** As [changedExpenses]. */
    fun changedSettlements(groupId: UUID, after: Long, upTo: Long, limit: Int): List<SettlementRecord> =
        Settlements.selectAll()
            .where {
                (Settlements.groupId eq groupId) and
                    (Settlements.version greater after) and
                    (Settlements.version lessEq upTo)
            }
            .orderBy(Settlements.version, SortOrder.ASC)
            .limit(limit)
            .map { it.toSettlement() }

    /** `false` if there is a settlement with this id already. */
    fun addSettlement(settlement: SettlementRecord): Boolean = Settlements.insertIgnore {
        it[id] = settlement.id
        it[groupId] = settlement.groupId
        it[from] = settlement.from
        it[to] = settlement.to
        it[amountMinor] = settlement.amountMinor
        it[isBankPayment] = settlement.isBankPayment
        it[position] = settlement.position
        it[version] = settlement.version
        it[isDeleted] = settlement.isDeleted
    }.insertedCount > 0

    fun markSettlementDeleted(id: UUID, version: Long) {
        Settlements.update({ Settlements.id eq id }) {
            it[isDeleted] = true
            it[Settlements.version] = version
        }
    }

    private fun addParticipants(expense: ExpenseRecord) {
        val participants = expense.details.split.participants
        Participants.batchInsert(participants.withIndex()) { (index, participant) ->
            this[Participants.expenseId] = expense.id
            this[Participants.memberId] = participant.memberId
            this[Participants.position] = index
            this[Participants.value] = participant.value
        }
    }

    private fun UpdateBuilder<*>.set(member: MemberRecord) {
        this[Members.userId] = member.userId
        this[Members.name] = member.name
        this[Members.isRemoved] = member.isRemoved
        this[Members.position] = member.position
        this[Members.joinedAt] = member.joinedAt
    }

    private fun UpdateBuilder<*>.set(expense: ExpenseRecord) {
        this[Expenses.title] = expense.details.title
        this[Expenses.amountMinor] = expense.details.amountMinor
        this[Expenses.paidBy] = expense.details.paidBy
        this[Expenses.splitKind] = expense.details.split.kind
        this[Expenses.version] = expense.version
        this[Expenses.isDeleted] = expense.isDeleted
        this[Expenses.changedBy] = expense.changedBy
        this[Expenses.changedAt] = expense.changedAt
        this[Expenses.bankPaymentId] = expense.bankPayment?.id
        this[Expenses.bankPaymentUserId] = expense.bankPayment?.userId
    }

    private fun Query.toGroups(): List<GroupRecord> {
        val groups = toList()
        val members = Members.selectAll().where { Members.groupId inList groups.map { it[Groups.id] } }
            .orderBy(Members.position, SortOrder.ASC)
            .groupBy({ it[Members.groupId] }, { it.toMember() })
        val invitations = Invitations.selectAll().where { Invitations.groupId inList groups.map { it[Groups.id] } }
            .map { it.toInvitation() }
            .groupBy { it.groupId }
        return groups.map {
            GroupRecord(
                id = it[Groups.id],
                name = it[Groups.name],
                currencyCode = it[Groups.currencyCode],
                version = it[Groups.version],
                members = members[it[Groups.id]].orEmpty(),
                invitations = invitations[it[Groups.id]].orEmpty(),
            )
        }
    }

    private fun ResultRow.toMember() = MemberRecord(
        id = this[Members.id],
        userId = this[Members.userId],
        name = this[Members.name],
        isRemoved = this[Members.isRemoved],
        position = this[Members.position],
        joinedAt = this[Members.joinedAt],
    )

    private fun ResultRow.toInvitation() = InvitationRecord(
        id = this[Invitations.id],
        groupId = this[Invitations.groupId],
        memberId = this[Invitations.memberId],
        userId = this[Invitations.userId],
        invitedBy = this[Invitations.invitedBy],
        createdAt = this[Invitations.createdAt],
    )

    private fun Query.toExpenses(): List<ExpenseRecord> {
        val expenses = toList()
        val participants = Participants.selectAll()
            .where { Participants.expenseId inList expenses.map { it[Expenses.id] } }
            .orderBy(Participants.position, SortOrder.ASC)
            .groupBy(
                keySelector = { it[Participants.expenseId] },
                valueTransform = { ParticipantRecord(it[Participants.memberId], it[Participants.value]) },
            )
        return expenses.map { it.toExpense(participants[it[Expenses.id]].orEmpty()) }
    }

    private fun ResultRow.toExpense(participants: List<ParticipantRecord>): ExpenseRecord {
        val bankUserId = this[Expenses.bankPaymentUserId]
        val bankPaymentId = this[Expenses.bankPaymentId]
        return ExpenseRecord(
            id = this[Expenses.id],
            groupId = this[Expenses.groupId],
            details = ExpenseDetails(
                title = this[Expenses.title],
                amountMinor = this[Expenses.amountMinor],
                paidBy = this[Expenses.paidBy],
                split = SplitRecord(this[Expenses.splitKind], participants),
            ),
            position = this[Expenses.position],
            version = this[Expenses.version],
            isDeleted = this[Expenses.isDeleted],
            changedBy = this[Expenses.changedBy],
            changedAt = this[Expenses.changedAt],
            // Without a user: they have deleted their profile, and it was nobody else's business.
            bankPayment = if (bankUserId != null && bankPaymentId != null) {
                BankPayment(bankUserId, bankPaymentId)
            } else {
                null
            },
        )
    }

    private fun ResultRow.toSettlement() = SettlementRecord(
        id = this[Settlements.id],
        groupId = this[Settlements.groupId],
        from = this[Settlements.from],
        to = this[Settlements.to],
        amountMinor = this[Settlements.amountMinor],
        isBankPayment = this[Settlements.isBankPayment],
        position = this[Settlements.position],
        version = this[Settlements.version],
        isDeleted = this[Settlements.isDeleted],
    )
}

private object Groups : Table("split_group") {
    val id = javaUUID("id")
    val name = text("name")
    val currencyCode = text("currency_code")
    val version = long("version")
}

private object Members : Table("split_member") {
    val id = javaUUID("id")
    val groupId = javaUUID("group_id")
    val userId = javaUUID("user_id").nullable()
    val name = text("name")
    val isRemoved = bool("is_removed")
    val position = long("position")
    val joinedAt = long("joined_at").nullable()
}

private object Invitations : Table("split_invitation") {
    val id = javaUUID("id")
    val groupId = javaUUID("group_id")
    val memberId = javaUUID("member_id")
    val userId = javaUUID("user_id")
    val invitedBy = javaUUID("invited_by")
    val createdAt = long("created_at")
}

private object JoinCodes : Table("split_join_code") {
    val hash = text("code_hash")
    val groupId = javaUUID("group_id")
    val createdBy = javaUUID("created_by")
    val expiresAt = long("expires_at")
}

private object Expenses : Table("split_expense") {
    val id = javaUUID("id")
    val groupId = javaUUID("group_id")
    val title = text("title")
    val amountMinor = long("amount_minor")
    val paidBy = javaUUID("paid_by")
    val splitKind = text("split_kind")
    val position = long("position")
    val version = long("version")
    val isDeleted = bool("is_deleted")
    val changedBy = javaUUID("changed_by").nullable()
    val changedAt = long("changed_at").nullable()
    val bankPaymentId = text("bank_payment_id").nullable()
    val bankPaymentUserId = javaUUID("bank_payment_user_id").nullable()
}

private object Participants : Table("split_expense_participant") {
    val expenseId = javaUUID("expense_id")
    val memberId = javaUUID("member_id")
    val position = integer("position")
    val value = long("value").nullable()
}

private object Changes : Table("split_expense_change") {
    val expenseId = javaUUID("expense_id")
    val changeId = javaUUID("change_id")
}

private object Settlements : Table("split_settlement") {
    val id = javaUUID("id")
    val groupId = javaUUID("group_id")
    val from = javaUUID("from_member_id")
    val to = javaUUID("to_member_id")
    val amountMinor = long("amount_minor")
    val isBankPayment = bool("is_bank_payment")
    val position = long("position")
    val version = long("version")
    val isDeleted = bool("is_deleted")
}
