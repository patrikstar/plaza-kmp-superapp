package io.github.patrikstar.plaza.shared.kernel

/**
 * How many [to] one [from] buys: `1 EUR = 48.498 UAH` is `ExchangeRate(EUR, UAH, unscaled = 48498, scale = 3)`.
 *
 * A decimal as [unscaled] × 10^-[scale], never a `Double`: rates come as decimal text, and binary floating point would
 * turn `48.498` into `48.49799999…` and conversions into off-by-one-kopiyka results. Trailing zeros are dropped, so
 * equal rates are equal objects.
 */
public data class ExchangeRate(
    val from: Currency,
    val to: Currency,
    val unscaled: Long,
    val scale: Int,
) {
    init {
        require(unscaled > 0) { "A rate is positive: $unscaled" }
        require(scale in 0..MAX_SCALE) { "Unsupported rate scale: $scale" }
        require(scale == 0 || unscaled % 10 != 0L) { "Not normalized: $unscaled × 10^-$scale" }
    }

    /**
     * [money] in [from] converted to [to], rounded half-even to [to]'s minor unit (banker's rounding: no bias over
     * many conversions).
     *
     * @throws ArithmeticException when the result doesn't fit in a [Money].
     */
    public fun convert(money: Money): Money {
        require(money.currency == from) { "Expected $from, got ${money.currency}" }
        val product = CheckedMath.multiplyExact(money.amountMinor, unscaled)
        // minor(to) = minor(from) / 10^fd(from) × rate × 10^fd(to)
        val exponent = to.fractionDigits - from.fractionDigits - scale
        val amountMinor = if (exponent >= 0) {
            CheckedMath.multiplyExact(product, pow10(exponent))
        } else {
            divideRoundingHalfEven(product, pow10(-exponent))
        }
        return Money(amountMinor, to)
    }

    /** The rate as plain decimal text, `48.498`, `0.0206`, `25`: for display next to a locale-formatted amount. */
    public fun toPlainString(): String {
        if (scale == 0) return unscaled.toString()
        val digits = unscaled.toString().padStart(scale + 1, '0')
        return digits.dropLast(scale) + "." + digits.takeLast(scale)
    }

    public companion object {
        private const val MAX_SCALE = 12

        /**
         * Parses a JSON number literal as the server sent it: `48.498`, `25`, `6.1E-5`. Fails on anything else,
         * on zero and negatives, and on more precision than a [Long] holds.
         */
        public fun parse(from: Currency, to: Currency, decimal: String): ExchangeRate {
            val (mantissa, exponent) = splitExponent(decimal)
            val separator = mantissa.indexOf('.')
            val integerPart = if (separator < 0) mantissa else mantissa.substring(0, separator)
            val fractionPart = if (separator < 0) "" else mantissa.substring(separator + 1)
            require(
                (integerPart + fractionPart).isNotEmpty() && (integerPart + fractionPart).all { it in '0'..'9' },
            ) { "Not a decimal: '$decimal'" }

            var digits = (integerPart + fractionPart).trimStart('0')
            var scale = fractionPart.length - exponent
            require(digits.isNotEmpty()) { "A rate is positive: '$decimal'" }
            while (scale > 0 && digits.endsWith('0')) {
                digits = digits.dropLast(1)
                scale--
            }
            if (scale < 0) {
                digits += "0".repeat(-scale)
                scale = 0
            }
            val unscaled = requireNotNull(digits.toLongOrNull()) { "Too precise for a rate: '$decimal'" }
            return ExchangeRate(from, to, unscaled, scale)
        }

        private fun splitExponent(decimal: String): Pair<String, Int> {
            val marker = decimal.indexOfFirst { it == 'e' || it == 'E' }
            if (marker < 0) return decimal to 0
            val exponent = requireNotNull(decimal.substring(marker + 1).toIntOrNull()) { "Not a decimal: '$decimal'" }
            return decimal.substring(0, marker) to exponent
        }

        private fun pow10(exponent: Int): Long {
            require(exponent in 0..18) { "10^$exponent doesn't fit in a Long" }
            var result = 1L
            repeat(exponent) { result *= 10 }
            return result
        }

        /** [dividend] / [divisor] (> 0), the half exactly between two results going to the even one. */
        private fun divideRoundingHalfEven(dividend: Long, divisor: Long): Long {
            val quotient = dividend / divisor
            val remainder = dividend % divisor
            if (remainder == 0L) return quotient
            val twiceRemainder = if (remainder < 0) -remainder * 2 else remainder * 2
            val roundsAway = twiceRemainder > divisor || (twiceRemainder == divisor && quotient % 2 != 0L)
            if (!roundsAway) return quotient
            return if (dividend < 0) quotient - 1 else quotient + 1
        }
    }
}
