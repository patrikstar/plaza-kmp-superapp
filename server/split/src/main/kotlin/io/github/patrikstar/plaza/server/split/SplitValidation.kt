package io.github.patrikstar.plaza.server.split

import io.github.patrikstar.plaza.feature.split.contract.ExpenseRequest
import io.github.patrikstar.plaza.feature.split.contract.GroupRequest
import io.github.patrikstar.plaza.feature.split.contract.MemberRequest
import io.github.patrikstar.plaza.feature.split.contract.SettlementRequest
import io.github.patrikstar.plaza.feature.split.contract.SplitDto
import io.github.patrikstar.plaza.feature.split.contract.SplitKinds
import io.github.patrikstar.plaza.feature.split.contract.SplitRules
import io.github.patrikstar.plaza.server.common.invalid
import io.github.patrikstar.plaza.server.common.textError
import io.github.patrikstar.plaza.server.common.uuid
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.contract.FieldError
import java.util.UUID

/** The group's name. */
internal fun GroupRequest.validatedName(): String {
    val name = name.trim()
    requireValid(nameError(name), invalid("currency") { currency !in SplitRules.CURRENCIES })
    return name
}

internal fun MemberRequest.validatedName(): String = name.trim().also { requireValid(nameError(it)) }

/** Everybody in it must be in [group]; removed ones may be, as they stay in their expenses (ADR-053). */
internal fun ExpenseRequest.validatedDetails(group: GroupRecord): ExpenseDetails {
    val title = title.trim()
    val paidBy = uuid(paidBy)
    val split = split.toRecord()
    requireValid(
        textError(title, SplitRules.MAX_TITLE_LENGTH)?.let { FieldError("title", it) },
        amountError(amountMinor),
        invalid("paidBy") { !group.hasMember(paidBy) },
        invalid("split") { !split.isValidFor(amountMinor) || !split.participants.all { group.hasMember(it.memberId) } },
        bankPaymentId?.let { id -> textError(id, MAX_PAYMENT_ID_LENGTH)?.let { FieldError("bankPaymentId", it) } },
    )
    return ExpenseDetails(title, amountMinor, paidBy, split)
}

/** Who pays, and to whom. */
internal fun SettlementRequest.validatedMembers(group: GroupRecord): Pair<UUID, UUID> {
    val from = uuid(from)
    val to = uuid(to)
    requireValid(
        amountError(amountMinor),
        invalid("from") { !group.hasMember(from) },
        invalid("to") { !group.hasMember(to) || to == from },
    )
    return from to to
}

private fun SplitDto.toRecord() =
    SplitRecord(kind, participants.map { ParticipantRecord(uuid(it.memberId), it.value) })

/** The rules of the apps' `Split` (ADR-019). */
private fun SplitRecord.isValidFor(amountMinor: Long): Boolean {
    if (participants.isEmpty() || participants.distinctBy { it.memberId }.size != participants.size) return false
    val values = participants.mapNotNull { it.value }
    if (kind == SplitKinds.EQUAL) return values.isEmpty()
    if (values.size != participants.size) return false
    return when (kind) {
        SplitKinds.EXACT -> values.areParts(of = amountMinor)
        SplitKinds.SHARES -> values.all { it in 1..SplitRules.MAX_SHARES }
        SplitKinds.PERCENT -> values.areParts(of = SplitRules.FULL_BASIS_POINTS)
        else -> false
    }
}

/** Each is checked before they are added up: huge ones would overflow to the right sum. */
private fun List<Long>.areParts(of: Long): Boolean = all { it in 1..of } && sum() == of

private fun nameError(name: String): FieldError? =
    textError(name, SplitRules.MAX_NAME_LENGTH)?.let { FieldError("name", it) }

private fun amountError(amountMinor: Long): FieldError? =
    invalid("amountMinor") { amountMinor !in 1..SplitRules.MAX_AMOUNT_MINOR }

private fun requireValid(vararg errors: FieldError?) {
    val found = errors.filterNotNull()
    if (found.isNotEmpty()) throw validationFailed(found)
}

/** Longer than any id the bank makes. */
private const val MAX_PAYMENT_ID_LENGTH = 64
