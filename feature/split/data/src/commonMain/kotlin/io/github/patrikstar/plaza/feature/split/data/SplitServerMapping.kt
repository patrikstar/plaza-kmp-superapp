package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.feature.split.contract.ExpenseRequest
import io.github.patrikstar.plaza.feature.split.contract.ExpenseResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupRequest
import io.github.patrikstar.plaza.feature.split.contract.GroupResponse
import io.github.patrikstar.plaza.feature.split.contract.InvitationResponse
import io.github.patrikstar.plaza.feature.split.contract.JoinCodeResponse
import io.github.patrikstar.plaza.feature.split.contract.MemberRequest
import io.github.patrikstar.plaza.feature.split.contract.ParticipantDto
import io.github.patrikstar.plaza.feature.split.contract.RemovedShares
import io.github.patrikstar.plaza.feature.split.contract.SettlementRequest
import io.github.patrikstar.plaza.feature.split.contract.SettlementResponse
import io.github.patrikstar.plaza.feature.split.contract.SplitDto
import io.github.patrikstar.plaza.feature.split.database.ExpenseWithParticipants
import io.github.patrikstar.plaza.feature.split.database.GroupWithChildren
import io.github.patrikstar.plaza.feature.split.database.SplitExpenseEntity
import io.github.patrikstar.plaza.feature.split.database.SplitGroupEntity
import io.github.patrikstar.plaza.feature.split.database.SplitMemberEntity
import io.github.patrikstar.plaza.feature.split.database.SplitOutboxEntity
import io.github.patrikstar.plaza.feature.split.database.SplitOutboxKind
import io.github.patrikstar.plaza.feature.split.database.SplitParticipantEntity
import io.github.patrikstar.plaza.feature.split.database.SplitSettlementEntity
import io.github.patrikstar.plaza.feature.split.domain.FreeName
import io.github.patrikstar.plaza.feature.split.domain.Invitation
import io.github.patrikstar.plaza.feature.split.domain.InvitationId
import io.github.patrikstar.plaza.feature.split.domain.JoinOffer
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.shared.kernel.bankCurrency

// The kinds of a split are stored as the server names them (`SplitKinds`), so they pass through as they are.

/** What [entry] tells the server, with everything as it is in this group now; `null` when there is nothing left to tell. */
internal fun GroupWithChildren.toOutgoing(entry: SplitOutboxEntity): OutgoingChange? = when (entry.kind) {
    SplitOutboxKind.GROUP -> OutgoingChange.Group(
        group.id,
        GroupRequest(group.name, group.currencyCode, myMemberId = members.first { it.isMe }.id),
    )
    SplitOutboxKind.MEMBER -> members.firstOrNull { it.id == entry.itemId }?.let {
        OutgoingChange.Member(group.id, it.id, MemberRequest(it.name))
    }
    SplitOutboxKind.MEMBER_REMOVAL -> OutgoingChange.RemovedMember(group.id, entry.itemId, RemovedShares.KEEP)
    SplitOutboxKind.MEMBER_REMOVAL_REDISTRIBUTED ->
        OutgoingChange.RemovedMember(group.id, entry.itemId, RemovedShares.REDISTRIBUTE)
    SplitOutboxKind.EXPENSE -> expenses.firstOrNull { it.expense.id == entry.itemId }?.let {
        OutgoingChange.Expense(group.id, entry.itemId, it.toRequest(changeId = checkNotNull(entry.changeId)))
    }
    SplitOutboxKind.EXPENSE_DELETION -> OutgoingChange.DeletedExpense(group.id, entry.itemId)
    SplitOutboxKind.SETTLEMENT -> settlements.firstOrNull { it.id == entry.itemId }?.let {
        OutgoingChange.Settlement(
            group.id,
            it.id,
            SettlementRequest(it.fromMemberId, it.toMemberId, it.amountMinor, it.isBankPayment),
        )
    }
    SplitOutboxKind.SETTLEMENT_DELETION -> OutgoingChange.DeletedSettlement(group.id, entry.itemId)
    else -> error("Outbox entry ${entry.position}: unknown kind '${entry.kind}'")
}

private fun ExpenseWithParticipants.toRequest(changeId: String) = ExpenseRequest(
    changeId = changeId,
    title = expense.title,
    amountMinor = expense.amountMinor,
    paidBy = expense.paidBy,
    split = SplitDto(
        kind = expense.splitKind,
        participants = participants.sortedBy { it.position }.map { ParticipantDto(it.memberId, it.value) },
    ),
    bankPaymentId = expense.bankPaymentId,
)

internal fun GroupResponse.toEntity(position: Long, syncedVersion: Long): SplitGroupEntity {
    // Groups are in the currencies that the bank has.
    val currency = bankCurrency(currency)
    return SplitGroupEntity(id, name, currency.code, currency.fractionDigits, position, syncedVersion)
}

internal fun GroupResponse.memberEntities(): List<SplitMemberEntity> = members.mapIndexed { index, member ->
    SplitMemberEntity(
        groupId = id,
        id = member.id,
        name = member.name,
        isMe = member.id == myMemberId,
        isRemoved = member.isRemoved,
        position = index + 1,
        hasAccount = member.hasAccount,
        isOwner = member.id == ownerId,
        invitedBy = member.invitedBy,
    )
}

internal fun ExpenseResponse.toEntity(groupId: String) = SplitExpenseEntity(
    id = id,
    groupId = groupId,
    title = title,
    amountMinor = amountMinor,
    paidBy = paidBy,
    splitKind = split.kind,
    position = position,
    bankPaymentId = bankPaymentId,
    changedBy = changedBy,
)

internal fun ExpenseResponse.participantEntities(): List<SplitParticipantEntity> =
    split.participants.mapIndexed { index, participant ->
        SplitParticipantEntity(
            expenseId = id,
            memberId = participant.memberId,
            position = index,
            value = participant.value,
        )
    }

internal fun SettlementResponse.toEntity(groupId: String) = SplitSettlementEntity(
    id = id,
    groupId = groupId,
    fromMemberId = from,
    toMemberId = to,
    amountMinor = amountMinor,
    position = position,
    isBankPayment = isBankPayment,
)

internal fun InvitationResponse.toDomain() = Invitation(InvitationId(id), groupName, invitedBy, memberCount)

internal fun JoinCodeResponse.toDomain() = JoinOffer(
    groupName = groupName,
    invitedBy = invitedBy,
    memberCount = memberCount,
    names = names.map { FreeName(MemberId(it.memberId), it.name) },
    isMember = isMember,
)
