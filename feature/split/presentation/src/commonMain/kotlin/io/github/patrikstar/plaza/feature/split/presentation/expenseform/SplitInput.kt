package io.github.patrikstar.plaza.feature.split.presentation.expenseform

import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.Split
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import io.github.patrikstar.plaza.shared.kernel.allocateUnits
import io.github.patrikstar.plaza.shared.kernel.remainderIndex
import kotlin.math.abs

/** The split part of the expense form: typed values → a domain [Split], or what is wrong with them. */
internal class SplitValidation(
    val split: Split?,
    val valueErrors: Map<String, SplitValueError>,
    val remainder: Remainder?,
) {
    /** Unsigned remainder in minor units (exact) or basis points (percent); [isOver] when too much was assigned. */
    class Remainder(val units: Long, val isOver: Boolean)
}

internal object SplitInput {

    /** [amount] `null`: not valid yet; values can still be checked one by one. */
    fun validate(
        mode: SplitMode,
        amount: Money?,
        participants: List<ParticipantItem>,
        currency: Currency,
    ): SplitValidation {
        val ids = participants.map { MemberId(it.id) }
        if (participants.isEmpty()) return SplitValidation(split = null, valueErrors = emptyMap(), remainder = null)
        return when (mode) {
            SplitMode.Equal -> SplitValidation(Split.Equal(ids), emptyMap(), remainder = null)
            SplitMode.Exact -> validateExact(amount, participants, currency)
            SplitMode.Shares -> validateShares(participants)
            SplitMode.Percent -> validatePercent(participants)
        }
    }

    private fun validateExact(
        amount: Money?,
        participants: List<ParticipantItem>,
        currency: Currency,
    ): SplitValidation {
        val errors = mutableMapOf<String, SplitValueError>()
        val amounts = mutableMapOf<MemberId, Money>()
        participants.forEach { participant ->
            when (val parsed = AmountParser.parse(participant.value, currency)) {
                is AmountParseResult.Invalid -> errors[participant.id] = parsed.error.toSplitError()
                is AmountParseResult.Valid -> amounts[MemberId(participant.id)] = parsed.money
            }
        }
        if (amount == null || errors.isNotEmpty()) return SplitValidation(null, errors, remainder = null)
        val difference = amount.amountMinor - amounts.values.sumOf { it.amountMinor }
        val remainder = if (difference == 0L) null else SplitValidation.Remainder(abs(difference), difference < 0)
        return SplitValidation(if (remainder == null) Split.Exact(amounts) else null, errors, remainder)
    }

    private fun validateShares(participants: List<ParticipantItem>): SplitValidation {
        val errors = mutableMapOf<String, SplitValueError>()
        val shares = mutableMapOf<MemberId, Int>()
        participants.forEach { participant ->
            val text = participant.value.trim()
            val count = text.toIntOrNull()
            when {
                text.isEmpty() -> errors[participant.id] = SplitValueError.Required
                count == null || text.any { !it.isDigit() } -> errors[participant.id] = SplitValueError.InvalidFormat
                count !in 1..Split.MAX_SHARES -> errors[participant.id] = SplitValueError.OutOfRange
                else -> shares[MemberId(participant.id)] = count
            }
        }
        return SplitValidation(if (errors.isEmpty()) Split.Shares(shares) else null, errors, remainder = null)
    }

    private fun validatePercent(participants: List<ParticipantItem>): SplitValidation {
        val errors = mutableMapOf<String, SplitValueError>()
        val basisPoints = mutableMapOf<MemberId, Int>()
        participants.forEach { participant ->
            when (val parsed = parseBasisPoints(participant.value)) {
                is ParsedPercent.Invalid -> errors[participant.id] = parsed.error
                is ParsedPercent.Valid -> basisPoints[MemberId(participant.id)] = parsed.basisPoints
            }
        }
        if (errors.isNotEmpty()) return SplitValidation(null, errors, remainder = null)
        val difference = Split.FULL_BASIS_POINTS.toLong() - basisPoints.values.sum()
        val remainder = if (difference == 0L) null else SplitValidation.Remainder(abs(difference), difference < 0)
        return SplitValidation(if (remainder == null) Split.Percent(basisPoints) else null, errors, remainder)
    }

    /** "25", "12,5", "33.33" → basis points; at most two fraction digits, more than 0 and at most 100. */
    fun parseBasisPoints(input: String): ParsedPercent {
        val text = input.trim().removeSuffix("%").trim()
        if (text.isEmpty()) return ParsedPercent.Invalid(SplitValueError.Required)
        val parts = text.split(',', '.')
        val wellFormed =
            parts.size <= 2 && parts.all { part -> part.all { it in '0'..'9' } } && parts.any { it.isNotEmpty() }
        if (!wellFormed || parts.getOrElse(1) { "" }.length > 2 || parts[0].length > 3) {
            return ParsedPercent.Invalid(SplitValueError.InvalidFormat)
        }
        val whole = parts[0].ifEmpty { "0" }.toInt()
        val fraction = parts.getOrElse(1) { "" }.padEnd(2, '0').toInt()
        val basisPoints = whole * 100 + fraction
        if (basisPoints !in 1..Split.FULL_BASIS_POINTS) return ParsedPercent.Invalid(SplitValueError.OutOfRange)
        return ParsedPercent.Valid(basisPoints)
    }

    /** 3 333 → "33.33", 2 500 → "25", 1 250 → "12.5": the same format [parseBasisPoints] reads. */
    fun formatBasisPoints(basisPoints: Long): String {
        val whole = basisPoints / 100
        val fraction = (basisPoints % 100).toString().padStart(2, '0').trimEnd('0')
        return if (fraction.isEmpty()) "$whole" else "$whole.$fraction"
    }

    /** Starting values when the user switches to [mode]: an even split they can adjust. */
    fun initialValues(mode: SplitMode, amount: Money?, participantIds: List<String>, payerId: String): List<String> {
        if (participantIds.isEmpty()) return emptyList()
        val recipient = remainderIndex(participantIds, payerId)
        val evenWeights = participantIds.map { 1L }
        return when (mode) {
            SplitMode.Equal -> participantIds.map { "" }
            SplitMode.Shares -> participantIds.map { "1" }
            SplitMode.Percent -> allocateUnits(
                Split.FULL_BASIS_POINTS.toLong(),
                evenWeights,
                recipient,
            ).map(::formatBasisPoints)
            SplitMode.Exact ->
                amount
                    ?.let {
                        allocateUnits(it.amountMinor, evenWeights, recipient).map { units ->
                            AmountParser.toInput(Money(units, it.currency))
                        }
                    }
                    ?: participantIds.map { "" }
        }
    }

    /** What the edit form shows for an existing expense's split. */
    fun modeAndValues(split: Split): Pair<SplitMode, Map<MemberId, String>> = when (split) {
        is Split.Equal -> SplitMode.Equal to emptyMap()
        is Split.Exact -> SplitMode.Exact to split.amounts.mapValues { AmountParser.toInput(it.value) }
        is Split.Shares -> SplitMode.Shares to split.shares.mapValues { it.value.toString() }
        is Split.Percent -> SplitMode.Percent to split.basisPoints.mapValues { formatBasisPoints(it.value.toLong()) }
    }

    private fun AmountInputError.toSplitError(): SplitValueError =
        when (this) {
            AmountInputError.Required -> SplitValueError.Required
            AmountInputError.InvalidFormat,
            AmountInputError.TooManyFractionDigits,
            -> SplitValueError.InvalidFormat
            AmountInputError.NotPositive,
            AmountInputError.TooLarge,
            -> SplitValueError.OutOfRange
        }
}

internal sealed interface ParsedPercent {
    data class Valid(val basisPoints: Int) : ParsedPercent
    data class Invalid(val error: SplitValueError) : ParsedPercent
}
