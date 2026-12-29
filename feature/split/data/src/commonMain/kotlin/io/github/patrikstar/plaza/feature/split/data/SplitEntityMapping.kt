package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.feature.split.database.GroupWithChildren
import io.github.patrikstar.plaza.feature.split.database.SplitExpenseEntity
import io.github.patrikstar.plaza.feature.split.database.SplitGroupEntity
import io.github.patrikstar.plaza.feature.split.database.SplitKind
import io.github.patrikstar.plaza.feature.split.database.SplitMemberEntity
import io.github.patrikstar.plaza.feature.split.database.SplitParticipantEntity
import io.github.patrikstar.plaza.feature.split.database.SplitSettlementEntity
import io.github.patrikstar.plaza.feature.split.domain.Expense
import io.github.patrikstar.plaza.feature.split.domain.ExpenseId
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.Member
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.Settlement
import io.github.patrikstar.plaza.feature.split.domain.SettlementId
import io.github.patrikstar.plaza.feature.split.domain.Split
import io.github.patrikstar.plaza.feature.split.domain.myBalance
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

/**
 * Rows to the domain model; lists in their domain order (newest first, members as they joined).
 *
 * @param showsUnsent marks what still waits to be sent.
 */
internal fun GroupWithChildren.toDomain(showsUnsent: Boolean = false): GroupDetails {
    val unsentIds = if (showsUnsent) outbox.mapTo(HashSet()) { it.itemId } else emptySet()
    val currency = Currency(group.currencyCode, group.currencyFractionDigits)
    val members = members.sortedBy { it.position }.map { it.toDomain() }
    val expenses = expenses.sortedByDescending { it.expense.position }.map { stored ->
        stored.expense.toDomain(stored.participants.sortedBy { it.position }, currency)
            .copy(isUnsent = stored.expense.id in unsentIds)
    }
    val settlements = settlements.sortedByDescending { it.position }.map {
        it.toDomain(currency).copy(isUnsent = it.id in unsentIds)
    }
    return GroupDetails(
        group = Group(
            id = GroupId(group.id),
            name = group.name,
            currency = currency,
            myBalance = myBalance(members, expenses, currency, settlements),
            memberCount = members.count { !it.isRemoved },
            hasUnsentChanges = unsentIds.isNotEmpty(),
        ),
        members = members,
        expenses = expenses,
        settlements = settlements,
    )
}

internal fun Group.toEntity(position: Long) = SplitGroupEntity(
    id = id.value,
    name = name,
    currencyCode = currency.code,
    currencyFractionDigits = currency.fractionDigits,
    position = position,
)

internal fun Member.toEntity(groupId: GroupId, position: Int) = SplitMemberEntity(
    groupId = groupId.value,
    id = id.value,
    name = name,
    isMe = isMe,
    isRemoved = isRemoved,
    position = position,
    hasAccount = hasAccount,
    isOwner = isOwner,
    invitedBy = invitedBy?.value,
)

private fun SplitMemberEntity.toDomain() = Member(
    id = MemberId(id),
    name = name,
    isMe = isMe,
    isRemoved = isRemoved,
    hasAccount = hasAccount,
    isOwner = isOwner,
    invitedBy = invitedBy?.let(::MemberId),
)

internal fun Expense.toEntity(groupId: GroupId, position: Long) = SplitExpenseEntity(
    id = id.value,
    groupId = groupId.value,
    title = title,
    amountMinor = amount.amountMinor,
    paidBy = paidBy.value,
    splitKind = when (split) {
        is Split.Equal -> SplitKind.EQUAL
        is Split.Exact -> SplitKind.EXACT
        is Split.Shares -> SplitKind.SHARES
        is Split.Percent -> SplitKind.PERCENT
    },
    position = position,
    bankPaymentId = bankPaymentId,
    changedBy = changedBy?.value,
)

/** One row per participant, in the split's order, carrying what the split's kind needs (see [SplitKind]). */
internal fun Expense.participantEntities(): List<SplitParticipantEntity> {
    val values: List<Long?> = when (val split = split) {
        is Split.Equal -> split.participants.map { null }
        is Split.Exact -> split.amounts.values.map { it.amountMinor }
        is Split.Shares -> split.shares.values.map { it.toLong() }
        is Split.Percent -> split.basisPoints.values.map { it.toLong() }
    }
    return participants.zip(values).mapIndexed { index, (member, value) ->
        SplitParticipantEntity(expenseId = id.value, memberId = member.value, position = index, value = value)
    }
}

/** [participants] in their stored order. An unknown kind (written by a newer version) fails the read loudly. */
private fun SplitExpenseEntity.toDomain(participants: List<SplitParticipantEntity>, currency: Currency): Expense {
    val members = participants.map { MemberId(it.memberId) }
    fun values() = participants.map { checkNotNull(it.value) { "Expense $id: participant without a value" } }
    val split = when (splitKind) {
        SplitKind.EQUAL -> Split.Equal(members)
        SplitKind.EXACT -> Split.Exact(members.zip(values().map { Money(it, currency) }).toMap())
        SplitKind.SHARES -> Split.Shares(members.zip(values().map { it.toInt() }).toMap())
        SplitKind.PERCENT -> Split.Percent(members.zip(values().map { it.toInt() }).toMap())
        else -> error("Expense $id: unknown split kind '$splitKind'")
    }
    return Expense(
        id = ExpenseId(id),
        title = title,
        amount = Money(amountMinor, currency),
        paidBy = MemberId(paidBy),
        split = split,
        bankPaymentId = bankPaymentId,
        changedBy = changedBy?.let(::MemberId),
    )
}

internal fun Settlement.toEntity(groupId: GroupId, position: Long) = SplitSettlementEntity(
    id = id.value,
    groupId = groupId.value,
    fromMemberId = from.value,
    toMemberId = to.value,
    amountMinor = amount.amountMinor,
    position = position,
    isBankPayment = isBankPayment,
)

private fun SplitSettlementEntity.toDomain(currency: Currency) = Settlement(
    id = SettlementId(id),
    from = MemberId(fromMemberId),
    to = MemberId(toMemberId),
    amount = Money(amountMinor, currency),
    isBankPayment = isBankPayment,
)
