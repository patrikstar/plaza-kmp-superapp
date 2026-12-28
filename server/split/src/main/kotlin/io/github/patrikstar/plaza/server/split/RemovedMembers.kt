package io.github.patrikstar.plaza.server.split

import io.github.patrikstar.plaza.feature.split.contract.SplitKinds
import io.github.patrikstar.plaza.shared.kernel.redistribute
import io.github.patrikstar.plaza.shared.kernel.remainderIndex
import java.util.UUID

/**
 * The expense shared by the others: the same rule as the apps' `Split.without` (ADR-019, ADR-053). Unchanged when [memberId]
 * is the only one who shares it.
 */
internal fun ExpenseDetails.withoutParticipant(memberId: UUID): ExpenseDetails {
    val participants = split.participants
    val others = participants.filter { it.memberId != memberId }
    if (others.isEmpty() || others.size == participants.size) return this
    val shared = when (split.kind) {
        SplitKinds.EXACT, SplitKinds.PERCENT -> {
            val parts = redistribute(
                parts = participants.map { checkNotNull(it.value) },
                removed = participants.indexOfFirst { it.memberId == memberId },
                remainderTo = remainderIndex(others.map { it.memberId }, paidBy),
            )
            others.zip(parts) { participant, part -> participant.copy(value = part) }
        }
        else -> others
    }
    return copy(split = split.copy(participants = shared))
}
