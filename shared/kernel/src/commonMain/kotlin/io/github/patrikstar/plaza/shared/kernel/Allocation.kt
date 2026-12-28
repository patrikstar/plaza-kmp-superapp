package io.github.patrikstar.plaza.shared.kernel

/**
 * Splits this amount into parts proportional to [weights], in minor units, without losing or creating a single one
 * (ADR-019): every part is `floor(amount × weight / total)`, and the remainder (fewer minor units than there are
 * weights) goes whole to the part at [remainderTo]. The parts always add up to this amount exactly, and the same
 * input gives the same output on every platform.
 *
 * Example: ₴ 100,00 by weights [1, 1, 1] with the remainder to index 0 → [33,34; 33,33; 33,33].
 *
 * @param weights non-negative, at least one positive; their sum may not exceed [MAX_TOTAL_WEIGHT] (percent in basis
 *   points or share counts are far below it), which keeps the integer math free of overflow.
 * @param remainderTo index of a part with a positive weight: someone who takes part.
 */
public fun Money.allocate(weights: List<Long>, remainderTo: Int): List<Money> =
    allocateUnits(amountMinor, weights, remainderTo).map { Money(it, currency) }

/** [Money.allocate] for plain units, e.g. 10 000 basis points (100 %) among percentages. Same rules. */
public fun allocateUnits(units: Long, weights: List<Long>, remainderTo: Int): List<Long> {
    require(units >= 0) { "Only a non-negative amount can be allocated: $units" }
    require(weights.isNotEmpty() && weights.all { it >= 0 }) { "Weights must be non-negative: $weights" }
    val total = weights.sum()
    require(total in 1..MAX_TOTAL_WEIGHT) { "Total weight must be in 1..$MAX_TOTAL_WEIGHT, was $total" }
    require(remainderTo in weights.indices && weights[remainderTo] > 0) {
        "The remainder must go to a part with a positive weight, index $remainderTo of $weights"
    }

    // floor(a·w/W) = (a / W)·w + ((a % W)·w) / W: each product stays below 2^62, unlike a·w.
    val wholeUnits = units / total
    val restUnits = units % total
    val parts = weights.map { weight -> wholeUnits * weight + restUnits * weight / total }.toMutableList()
    parts[remainderTo] += units - parts.sum()
    return parts
}

/**
 * Who gets the remainder of a shared expense (ADR-053): [payer] if they take part, otherwise the first of [participants].
 * Never "me": that is another person on every phone, and the balances of one group would differ.
 */
public fun <T> remainderIndex(participants: List<T>, payer: T): Int {
    require(participants.isNotEmpty()) { "Nobody takes part" }
    return participants.indexOf(payer).coerceAtLeast(0)
}

/**
 * Takes the part at [removed] out of [parts] and gives it to the others, in proportion to what they already have; the sum
 * stays the same (ADR-019).
 *
 * @param remainderTo an index in the result, which has one part less.
 */
public fun redistribute(parts: List<Long>, removed: Int, remainderTo: Int): List<Long> =
    allocateUnits(parts.sum(), parts.filterIndexed { index, _ -> index != removed }, remainderTo)

/** The largest total weight [allocate] accepts. */
public const val MAX_TOTAL_WEIGHT: Long = Int.MAX_VALUE.toLong()
