package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.shared.kernel.Money
import io.github.patrikstar.plaza.shared.kernel.allocate
import io.github.patrikstar.plaza.shared.kernel.allocateUnits

/**
 * How an expense is shared (ADR-019). Every kind lists its participants in a stable order; amounts are computed in
 * minor units with `Money.allocate`, so the shares add up to the expense amount exactly.
 */
public sealed interface Split {
    /** Who shares the cost, in a stable order. Not empty, no duplicates. */
    public val participants: List<MemberId>

    /** Everyone pays the same. */
    public data class Equal(override val participants: List<MemberId>) : Split {
        init {
            requireParticipants(participants)
        }
    }

    /** Everyone pays the amount given; the amounts must add up to the expense amount ([Expense] checks it). */
    public data class Exact(val amounts: Map<MemberId, Money>) : Split {
        override val participants: List<MemberId> get() = amounts.keys.toList()

        init {
            requireParticipants(participants)
            require(amounts.values.all { it.isPositive }) { "Every exact amount must be positive: $amounts" }
        }
    }

    /** Proportional to whole shares: 2 shares pay twice as much as 1 (a couple and a single person). */
    public data class Shares(val shares: Map<MemberId, Int>) : Split {
        override val participants: List<MemberId> get() = shares.keys.toList()

        init {
            requireParticipants(participants)
            require(shares.values.all { it in 1..MAX_SHARES }) { "Shares must be in 1..$MAX_SHARES: $shares" }
        }
    }

    /** Percent of the amount in basis points (25,5 % = 2 550); they add up to 100 % ([FULL_BASIS_POINTS]). */
    public data class Percent(val basisPoints: Map<MemberId, Int>) : Split {
        override val participants: List<MemberId> get() = basisPoints.keys.toList()

        init {
            requireParticipants(participants)
            require(basisPoints.values.all { it > 0 }) { "Every percentage must be positive: $basisPoints" }
            require(basisPoints.values.sum() == FULL_BASIS_POINTS) { "Percentages must add up to 100 %: $basisPoints" }
        }
    }

    public companion object {
        public const val MAX_SHARES: Int = 1_000
        public const val FULL_BASIS_POINTS: Int = 100_00
    }
}

private fun requireParticipants(participants: List<MemberId>) {
    require(participants.isNotEmpty()) { "An expense needs at least one participant" }
    require(participants.toSet().size == participants.size) { "Duplicate participants: $participants" }
}

/**
 * What each participant owes for [amount] under this split, in participant order.
 *
 * The remainder of a proportional split goes whole to one participant, chosen so every client and the server agree
 * (ADR-019): me if I take part, otherwise the payer if they take part, otherwise the first participant.
 */
public fun Split.shares(amount: Money, payer: MemberId, me: MemberId): Map<MemberId, Money> {
    val weights: List<Long> = when (this) {
        is Split.Exact -> return amounts
        is Split.Equal -> participants.map { 1L }
        is Split.Shares -> shares.values.map { it.toLong() }
        is Split.Percent -> basisPoints.values.map { it.toLong() }
    }
    val recipient = when {
        me in participants -> me
        payer in participants -> payer
        else -> participants.first()
    }
    val parts = amount.allocate(weights, remainderTo = participants.indexOf(recipient))
    return participants.zip(parts).toMap()
}

/**
 * The same split without [member], whose share goes to the others ([MemberRemoval.RedistributeShares]): equal and
 * shares simply drop them; percentages and exact amounts give their part to the others in proportion to what they
 * already had, the remainder to me if I take part, otherwise to the first of them. A split where [member] is the only
 * participant is returned unchanged.
 */
public fun Split.without(member: MemberId, me: MemberId): Split {
    if (member !in participants || participants.size == 1) return this
    val others = participants - member
    val recipientIndex = others.indexOf(me).coerceAtLeast(0)
    return when (this) {
        is Split.Equal -> Split.Equal(others)
        is Split.Shares -> Split.Shares(shares - member)
        is Split.Percent -> {
            val weights = others.map { basisPoints.getValue(it).toLong() }
            val parts = allocateUnits(Split.FULL_BASIS_POINTS.toLong(), weights, recipientIndex)
            Split.Percent(others.zip(parts.map { it.toInt() }).toMap())
        }
        is Split.Exact -> {
            val total = amounts.values.reduce(Money::plus)
            val parts = total.allocate(others.map { amounts.getValue(it).amountMinor }, recipientIndex)
            Split.Exact(others.zip(parts).toMap())
        }
    }
}
