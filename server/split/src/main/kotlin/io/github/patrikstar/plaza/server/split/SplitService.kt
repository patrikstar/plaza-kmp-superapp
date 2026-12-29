package io.github.patrikstar.plaza.server.split

import io.github.patrikstar.plaza.feature.split.contract.ExpenseRequest
import io.github.patrikstar.plaza.feature.split.contract.ExpenseResponse
import io.github.patrikstar.plaza.feature.split.contract.FreeNameResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupChangesResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupRequest
import io.github.patrikstar.plaza.feature.split.contract.GroupResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupVersionResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupsResponse
import io.github.patrikstar.plaza.feature.split.contract.InvitationResponse
import io.github.patrikstar.plaza.feature.split.contract.InvitationsResponse
import io.github.patrikstar.plaza.feature.split.contract.JoinCodeResponse
import io.github.patrikstar.plaza.feature.split.contract.JoinedGroupResponse
import io.github.patrikstar.plaza.feature.split.contract.MemberRequest
import io.github.patrikstar.plaza.feature.split.contract.MemberResponse
import io.github.patrikstar.plaza.feature.split.contract.NewJoinCodeResponse
import io.github.patrikstar.plaza.feature.split.contract.ParticipantDto
import io.github.patrikstar.plaza.feature.split.contract.RemovedShares
import io.github.patrikstar.plaza.feature.split.contract.SettlementRequest
import io.github.patrikstar.plaza.feature.split.contract.SettlementResponse
import io.github.patrikstar.plaza.feature.split.contract.SplitApiErrorCodes
import io.github.patrikstar.plaza.feature.split.contract.SplitDto
import io.github.patrikstar.plaza.feature.split.contract.SplitRules
import io.github.patrikstar.plaza.feature.split.contract.SplitSignal
import io.github.patrikstar.plaza.server.common.ApiException
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.User
import io.github.patrikstar.plaza.server.common.UserDirectory
import io.github.patrikstar.plaza.server.common.conflict
import io.github.patrikstar.plaza.server.common.notFound
import io.github.patrikstar.plaza.server.common.uuid
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.FieldError
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import io.ktor.http.HttpStatusCode
import java.security.SecureRandom
import java.time.Clock
import java.util.UUID
import kotlin.time.Duration.Companion.hours

/**
 * Groups, who is in them, their expenses and settlements (ADR-053). Every change happens while the group is locked and takes
 * its next versions, so an app that has seen version 5 misses nothing by asking for what came after 5.
 *
 * Every write can be repeated: an app that never got the answer sends it again.
 */
internal class SplitService(
    private val store: SplitStore,
    private val users: UserDirectory,
    private val live: LiveConnections,
    private val clock: Clock,
    private val random: SecureRandom,
) {
    suspend fun groups(userId: UUID): GroupsResponse = store.transaction {
        GroupsResponse(groupsOf(userId).map { GroupVersionResponse(it.id.toString(), it.version) })
    }

    suspend fun createGroup(userId: UUID, groupId: String, request: GroupRequest) {
        val id = uuid(groupId)
        val myMemberId = uuid(request.myMemberId)
        val name = request.validatedName()
        val myName = users.find(listOf(userId))[userId]?.name.orEmpty()
        val isAdded = store.transaction {
            if (addGroup(id, name, request.currency, version = FIRST_VERSION)) {
                val me = MemberRecord(
                    id = myMemberId,
                    userId = userId,
                    name = myName,
                    isRemoved = false,
                    position = FIRST_VERSION,
                    joinedAt = clock.millis(),
                )
                if (!addMember(id, me)) throw idTaken()
                true
            } else {
                // Sent again, or the id is somebody else's.
                if (findGroup(id)?.memberOf(userId)?.id != myMemberId) throw idTaken()
                false
            }
        }
        if (isAdded) live.send(userId, SplitSignal.CHANGED)
    }

    suspend fun changes(userId: UUID, groupId: String, after: Long): GroupChangesResponse {
        val id = uuid(groupId)
        val page = store.transaction {
            // First, and nothing newer than it is read: what changes meanwhile is asked for the next time.
            val group = requireGroup(findGroup(id), userId)
            val limit = PAGE_SIZE + 1
            val expenses = changedExpenses(id, after, upTo = group.version, limit)
            val settlements = changedSettlements(id, after, upTo = group.version, limit)
            ChangesPage(group, expenses, settlements)
        }
        val people = users.find(page.group.members.mapNotNull { it.userId })
        val (deletedExpenses, expenses) = page.expenses.partition { it.isDeleted }
        val (deletedSettlements, settlements) = page.settlements.partition { it.isDeleted }
        return GroupChangesResponse(
            group = page.group.toResponse(userId, people),
            expenses = expenses.map { it.toResponse(userId) },
            deletedExpenses = deletedExpenses.map { it.id.toString() },
            settlements = settlements.map { it.toResponse() },
            deletedSettlements = deletedSettlements.map { it.id.toString() },
            upTo = page.upTo,
            hasMore = page.hasMore,
        )
    }

    suspend fun addMember(userId: UUID, groupId: String, memberId: String, request: MemberRequest) {
        val id = uuid(memberId)
        val name = request.validatedName()
        change(userId, groupId) { change ->
            if (change.group.hasMember(id)) return@change
            requireRoom(change.group)
            val member = MemberRecord(
                id = id,
                userId = null,
                name = name,
                isRemoved = false,
                position = change.nextVersion(),
                joinedAt = null,
            )
            if (!addMember(change.group.id, member)) throw idTaken()
        }
    }

    /** The server splits the shares anew, and not the app: it knows expenses that the owner's phone hasn't seen yet. */
    suspend fun removeMember(userId: UUID, groupId: String, memberId: String, shares: String?) {
        val id = uuid(memberId)
        if (shares != RemovedShares.KEEP && shares != RemovedShares.REDISTRIBUTE) {
            throw validationFailed(listOf(FieldError("shares", ValidationCodes.INVALID_FORMAT)))
        }
        change(userId, groupId) { change ->
            if (change.group.owner.id != change.me.id) {
                throw ApiException(HttpStatusCode.Forbidden, SplitApiErrorCodes.NOT_OWNER, "Only the owner may do this")
            }
            val member = change.group.members.firstOrNull { it.id == id } ?: throw notFound("This member")
            if (member.id == change.me.id) throw conflict(SplitApiErrorCodes.MEMBER_IS_ME, "This is the caller")
            if (member.isRemoved) return@change
            updateMember(member.copy(isRemoved = true))
            change.group.invitations.firstOrNull { it.memberId == id }?.let { withdraw(change, it) }
            // Whoever is removed may have a photo of one.
            if (member.userId != null) deleteCodes(change.group.id)
            change.nextVersion()
            if (shares == RemovedShares.KEEP) return@change
            expensesSharedBy(id).forEach { expense ->
                val details = expense.details.withoutParticipant(id)
                if (details != expense.details) {
                    updateExpense(expense.copy(details = details, version = change.nextVersion()))
                }
            }
        }
    }

    /** Whoever leaves stays in the expenses. Whoever joined first after them owns the group then. */
    suspend fun leave(userId: UUID, groupId: String) = change(userId, groupId) { change ->
        change.nextVersion()
        if (change.group.accounts.size == 1) {
            change.group.invitations.forEach { change.alsoTell += it.userId }
            deleteGroup(change.group.id)
        } else {
            updateMember(change.me.copy(isRemoved = true))
        }
    }

    suspend fun invitations(userId: UUID): InvitationsResponse {
        val (invitations, groups) = store.transaction {
            val invitations = invitationsOf(userId)
            invitations to findGroups(invitations.map { it.groupId }).associateBy { it.id }
        }
        val inviters = invitations.associate { invitation ->
            invitation.id to groups.getValue(invitation.groupId).members.first { it.id == invitation.invitedBy }
        }
        val people = users.find(inviters.values.mapNotNull { it.userId })
        return InvitationsResponse(
            invitations.map { invitation ->
                val group = groups.getValue(invitation.groupId)
                val inviter = inviters.getValue(invitation.id)
                InvitationResponse(
                    id = invitation.id.toString(),
                    groupName = group.name,
                    invitedBy = people[inviter.userId]?.name ?: inviter.name,
                    memberCount = group.members.count { !it.isRemoved },
                )
            },
        )
    }

    suspend fun invite(userId: UUID, groupId: String, memberId: String, email: String) {
        val id = uuid(memberId)
        val person = users.findByEmail(email)
            ?: throw ApiException(HttpStatusCode.NotFound, SplitApiErrorCodes.PERSON_NOT_FOUND, "Nobody has this email")
        change(userId, groupId) { change ->
            val group = change.group
            val member = group.members.firstOrNull { it.id == id } ?: throw notFound("This member")
            val waiting = group.invitations.filter { it.memberId == id || it.userId == person.id }
            val isRepeated = waiting.any { it.memberId == id && it.userId == person.id }
            if (isRepeated) return@change
            if (group.memberOf(person.id) != null || waiting.any { it.userId == person.id }) {
                throw conflict(SplitApiErrorCodes.PERSON_IN_GROUP, "This person is in the group, or invited")
            }
            if (member.userId != null || member.isRemoved || waiting.isNotEmpty()) {
                throw conflict(SplitApiErrorCodes.MEMBER_TAKEN, "This member can't be somebody else")
            }
            addInvitation(
                InvitationRecord(UUID.randomUUID(), group.id, id, person.id, invitedBy = change.me.id, clock.millis()),
            )
            change.nextVersion()
            change.alsoTell += person.id
        }
    }

    suspend fun withdrawInvitation(userId: UUID, groupId: String, memberId: String) {
        val id = uuid(memberId)
        change(userId, groupId) { change ->
            val invitation = change.group.invitations.firstOrNull { it.memberId == id } ?: return@change
            if (invitation.invitedBy != change.me.id && change.group.owner.id != change.me.id) {
                throw ApiException(
                    HttpStatusCode.Forbidden,
                    SplitApiErrorCodes.NOT_OWNER,
                    "Somebody else has invited them",
                )
            }
            withdraw(change, invitation)
            change.nextVersion()
        }
    }

    private fun SplitRecords.withdraw(change: GroupChange, invitation: InvitationRecord) {
        deleteInvitation(invitation.id)
        change.alsoTell += invitation.userId
    }

    suspend fun accept(userId: UUID, invitationId: String) = answer(userId, invitationId) { group, invitation ->
        become(userId, group, group.members.first { it.id == invitation.memberId })
    }

    /**
     * [userId] gets the place of [name]. Whoever was in the group before is the same member again. Only if expenses were already
     * put on the new name, it becomes them, and the former member stays behind as a name: two members can't be made one.
     */
    private fun SplitRecords.become(userId: UUID, group: GroupRecord, name: MemberRecord) {
        val former = group.formerMemberOf(userId)
        val now = clock.millis()
        if (former != null && !isInvolved(name.id)) {
            updateMember(former.copy(isRemoved = false, joinedAt = now))
            updateMember(name.copy(isRemoved = true))
        } else {
            // First: an account is only one member of a group.
            former?.let { updateMember(it.copy(userId = null, joinedAt = null)) }
            updateMember(name.copy(userId = userId, joinedAt = now))
        }
    }

    /** The member stays, as a name. */
    suspend fun decline(userId: UUID, invitationId: String) = answer(userId, invitationId) { _, _ -> }

    private suspend fun answer(
        userId: UUID,
        invitationId: String,
        block: SplitRecords.(GroupRecord, InvitationRecord) -> Unit,
    ) {
        val id = uuid(invitationId)
        val affected = store.transaction {
            val groupId = findInvitation(id)?.takeIf { it.userId == userId }?.groupId
            val group = groupId?.let { lockGroup(it) }
            // Read again with the group: it may have been taken back while the lock was waited for.
            val invitation = group?.invitations?.firstOrNull { it.id == id } ?: throw notFound("This invitation")
            deleteInvitation(id)
            block(group, invitation)
            updateVersion(group.id, group.version + 1)
            group.accounts + userId
        }
        affected.forEach { live.send(it, SplitSignal.CHANGED) }
    }

    suspend fun createCode(userId: UUID, groupId: String): NewJoinCodeResponse {
        val id = uuid(groupId)
        val code = JoinCode.create(random)
        val now = clock.millis()
        store.transaction {
            // Locked: turning the codes off, or removing whoever asks for one, comes before it or after it.
            val me = checkNotNull(requireGroup(lockGroup(id), userId).memberOf(userId))
            deleteCodesExpiredAt(now)
            addCode(
                JoinCodeRecord(code.hash, id, createdBy = me.id, expiresAt = now + CODE_LIFETIME.inWholeMilliseconds),
            )
        }
        return NewJoinCodeResponse(code.value)
    }

    suspend fun turnCodesOff(userId: UUID, groupId: String) = change(userId, groupId) { change ->
        if (change.group.owner.id != change.me.id) {
            throw ApiException(HttpStatusCode.Forbidden, SplitApiErrorCodes.NOT_OWNER, "Only the owner may do this")
        }
        deleteCodes(change.group.id)
    }

    suspend fun openCode(userId: UUID, code: String): JoinCodeResponse {
        val (group, inviter) = store.transaction {
            val record = requireCode(code)
            val group = findGroup(record.groupId) ?: throw codeEnded()
            group to group.members.first { it.id == record.createdBy }
        }
        val people = users.find(listOfNotNull(inviter.userId))
        val isComingBack = group.formerMemberOf(userId) != null
        return JoinCodeResponse(
            groupName = group.name,
            invitedBy = people[inviter.userId]?.name ?: inviter.name,
            memberCount = group.members.count { !it.isRemoved },
            names = if (isComingBack) {
                emptyList()
            } else {
                group.freeNamesFor(userId).map { FreeNameResponse(it.id.toString(), it.name) }
            },
            isMember = group.memberOf(userId) != null,
        )
    }

    /** @param memberId which name they are; `null` adds a member, or brings back who they were. */
    suspend fun joinWithCode(userId: UUID, code: String, memberId: String?): JoinedGroupResponse {
        val nameId = memberId?.let { uuid(it) }
        val myName = users.find(listOf(userId))[userId]?.name.orEmpty()
        val (group, affected) = store.transaction {
            val group = lockGroup(requireCode(code).groupId) ?: throw codeEnded()
            // Again: it may have been turned off while the lock was waited for.
            requireCode(code)
            if (group.memberOf(userId) != null) return@transaction group to emptySet()
            group.invitations.firstOrNull { it.userId == userId }?.let { deleteInvitation(it.id) }
            val former = group.formerMemberOf(userId)
            when {
                nameId != null -> {
                    val name = group.freeNamesFor(userId).firstOrNull { it.id == nameId }
                        ?: throw conflict(SplitApiErrorCodes.MEMBER_TAKEN, "Somebody else is this member")
                    become(userId, group, name)
                }
                former != null -> updateMember(former.copy(isRemoved = false, joinedAt = clock.millis()))
                else -> {
                    requireRoom(group)
                    val me = MemberRecord(
                        id = UUID.randomUUID(),
                        userId = userId,
                        name = myName,
                        isRemoved = false,
                        position = group.version + 1,
                        joinedAt = clock.millis(),
                    )
                    addMember(group.id, me)
                }
            }
            updateVersion(group.id, group.version + 1)
            group to group.accounts + userId
        }
        affected.forEach { live.send(it, SplitSignal.CHANGED) }
        return JoinedGroupResponse(group.id.toString())
    }

    private fun SplitRecords.requireCode(code: String): JoinCodeRecord =
        findCode(JoinCode(code).hash)?.takeIf { it.expiresAt > clock.millis() } ?: throw codeEnded()

    private fun requireRoom(group: GroupRecord) {
        if (group.members.size >= SplitRules.MAX_MEMBERS) {
            throw conflict(SplitApiErrorCodes.GROUP_FULL, "The group has ${SplitRules.MAX_MEMBERS} members")
        }
    }

    /** The last one to get here wins as a whole; only a deletion is final. */
    suspend fun putExpense(userId: UUID, groupId: String, expenseId: String, request: ExpenseRequest) {
        val id = uuid(expenseId)
        val changeId = uuid(request.changeId)
        change(userId, groupId) { change ->
            val details = request.validatedDetails(change.group)
            val existing = findExpense(id)
            if (existing == null) {
                add(change, id, details, request.bankPaymentId?.let { BankPayment(userId, it) })
            } else {
                if (existing.groupId != change.group.id) throw idTaken()
                if (existing.isDeleted || hasChange(id, changeId)) return@change
                if (existing.details != details) {
                    updateExpense(
                        existing.copy(
                            details = details,
                            version = change.nextVersion(),
                            changedBy = change.me.id,
                            changedAt = clock.millis(),
                        ),
                    )
                }
            }
            addChange(id, changeId)
        }
    }

    private fun SplitRecords.add(change: GroupChange, id: UUID, details: ExpenseDetails, bankPayment: BankPayment?) {
        val version = change.nextVersion()
        val expense = ExpenseRecord(
            id = id,
            groupId = change.group.id,
            details = details,
            position = version,
            version = version,
            bankPayment = bankPayment,
        )
        if (addExpense(expense)) return
        if (bankPayment != null && hasExpenseFrom(bankPayment)) {
            throw conflict(SplitApiErrorCodes.BANK_PAYMENT_USED, "Another expense is made from this payment")
        }
        throw idTaken()
    }

    /** Nothing to do for one that never got here: it was deleted before it was sent. */
    suspend fun deleteExpense(userId: UUID, groupId: String, expenseId: String) {
        val id = uuid(expenseId)
        change(userId, groupId) { change ->
            val expense = findExpense(id) ?: return@change
            if (expense.groupId != change.group.id) throw notFound("This expense")
            if (expense.isDeleted) return@change
            // The payment can become another expense.
            updateExpense(expense.copy(isDeleted = true, bankPayment = null, version = change.nextVersion()))
        }
    }

    /** One that is there already, or was deleted, stays as it is. */
    suspend fun addSettlement(userId: UUID, groupId: String, settlementId: String, request: SettlementRequest) {
        val id = uuid(settlementId)
        change(userId, groupId) { change ->
            val (from, to) = request.validatedMembers(change.group)
            val existing = findSettlement(id)
            if (existing != null) {
                if (existing.groupId != change.group.id) throw idTaken()
                return@change
            }
            val version = change.nextVersion()
            val settlement = SettlementRecord(
                id = id,
                groupId = change.group.id,
                from = from,
                to = to,
                amountMinor = request.amountMinor,
                isBankPayment = request.isBankPayment,
                position = version,
                version = version,
            )
            if (!addSettlement(settlement)) throw idTaken()
        }
    }

    suspend fun deleteSettlement(userId: UUID, groupId: String, settlementId: String) {
        val id = uuid(settlementId)
        change(userId, groupId) { change ->
            val settlement = findSettlement(id) ?: return@change
            if (settlement.groupId != change.group.id) throw notFound("This settlement")
            if (settlement.isDeleted) return@change
            if (settlement.isBankPayment) {
                throw conflict(SplitApiErrorCodes.SETTLEMENT_PAID_BY_BANK, "The money has moved")
            }
            markSettlementDeleted(id, change.nextVersion())
        }
    }

    /** @property me the member who makes the change. */
    private class GroupChange(val group: GroupRecord, val me: MemberRecord) {
        var version: Long = group.version
            private set

        /** Besides the members. */
        val alsoTell = mutableSetOf<UUID>()

        /** Every changed row takes its own: pages of changes end between two versions. */
        fun nextVersion(): Long = ++version
    }

    /** A [block] that takes no version changes nothing, and nobody is told. */
    private suspend fun change(userId: UUID, groupId: String, block: SplitRecords.(GroupChange) -> Unit) {
        val id = uuid(groupId)
        val affected = store.transaction {
            val group = requireGroup(lockGroup(id), userId)
            val change = GroupChange(group, me = checkNotNull(group.memberOf(userId)))
            block(change)
            if (change.version == group.version) {
                emptySet()
            } else {
                updateVersion(group.id, change.version)
                // As it was before: whoever has just been removed must hear of it, too.
                group.accounts + change.alsoTell
            }
        }
        // After the transaction: whoever hears of the change must find it. Also the other devices of who made it.
        affected.forEach { live.send(it, SplitSignal.CHANGED) }
    }

    private fun requireGroup(found: GroupRecord?, userId: UUID): GroupRecord =
        found?.takeIf { it.memberOf(userId) != null } ?: throw notFound("This group")
}

/** The first [PAGE_SIZE] changes of what was found, whichever table they are from. */
private class ChangesPage(
    val group: GroupRecord,
    foundExpenses: List<ExpenseRecord>,
    foundSettlements: List<SettlementRecord>,
) {
    private val versions = (foundExpenses.map { it.version } + foundSettlements.map { it.version }).sorted()
    val hasMore = versions.size > PAGE_SIZE
    val upTo = if (hasMore) versions[PAGE_SIZE - 1] else group.version
    val expenses = foundExpenses.filter { it.version <= upTo }
    val settlements = foundSettlements.filter { it.version <= upTo }
}

private fun GroupRecord.toResponse(userId: UUID, people: Map<UUID, User>) = GroupResponse(
    id = id.toString(),
    name = name,
    currency = currencyCode,
    ownerId = owner.id.toString(),
    myMemberId = checkNotNull(memberOf(userId)).id.toString(),
    members = members.map { member ->
        MemberResponse(
            id = member.id.toString(),
            name = people[member.userId]?.name ?: member.name,
            hasAccount = member.userId != null,
            isRemoved = member.isRemoved,
            invitedBy = invitations.firstOrNull { it.memberId == member.id }?.invitedBy?.toString(),
        )
    },
)

private fun ExpenseRecord.toResponse(userId: UUID) = ExpenseResponse(
    id = id.toString(),
    title = details.title,
    amountMinor = details.amountMinor,
    paidBy = details.paidBy.toString(),
    split = SplitDto(
        kind = details.split.kind,
        participants = details.split.participants.map { ParticipantDto(it.memberId.toString(), it.value) },
    ),
    position = position,
    changedBy = changedBy?.toString(),
    changedAt = changedAt,
    bankPaymentId = bankPayment?.takeIf { it.userId == userId }?.id,
)

private fun SettlementRecord.toResponse() = SettlementResponse(
    id = id.toString(),
    from = from.toString(),
    to = to.toString(),
    amountMinor = amountMinor,
    isBankPayment = isBankPayment,
    position = position,
)

private fun idTaken() = conflict(ApiErrorCodes.VERSION_CONFLICT, "Something else has this id")

private fun codeEnded() =
    ApiException(HttpStatusCode.NotFound, SplitApiErrorCodes.CODE_ENDED, "This code doesn't work any more")

private val CODE_LIFETIME = 24.hours
private const val FIRST_VERSION = 1L
private const val PAGE_SIZE = 200
