package io.github.patrikstar.plaza.shared.kernel

/**
 * An amount of money in minor units (kopiyky, cents) of a [currency].
 *
 * Why `Long` minor units and not `Double`: binary floating point can't represent 0.10 exactly
 * (0.1 + 0.2 != 0.3), and rounding errors in money accumulate. Integer minor units are exact and
 * identical on JVM, Android and iOS. Range: ±92 233 720 368 547 758.07 in a 2-digit currency.
 *
 * No formatting here: "₴ 1 234,50" depends on the user's locale and belongs to presentation.
 */
public data class Money(
    val amountMinor: Long,
    val currency: Currency,
) : Comparable<Money> {

    public val isZero: Boolean get() = amountMinor == 0L
    public val isPositive: Boolean get() = amountMinor > 0L
    public val isNegative: Boolean get() = amountMinor < 0L

    public operator fun plus(other: Money): Money {
        requireSameCurrency(other)
        return Money(CheckedMath.addExact(amountMinor, other.amountMinor), currency)
    }

    public operator fun minus(other: Money): Money {
        requireSameCurrency(other)
        return Money(CheckedMath.addExact(amountMinor, CheckedMath.negateExact(other.amountMinor)), currency)
    }

    public operator fun unaryMinus(): Money = Money(CheckedMath.negateExact(amountMinor), currency)

    /** Only amounts of the same currency are comparable — comparing UAH with EUR is a programming error. */
    override fun compareTo(other: Money): Int {
        requireSameCurrency(other)
        return amountMinor.compareTo(other.amountMinor)
    }

    private fun requireSameCurrency(other: Money) {
        require(currency == other.currency) { "Currency mismatch: $currency vs ${other.currency}" }
    }

    override fun toString(): String = "$amountMinor $currency (minor units)"

    public companion object {
        public fun zero(currency: Currency): Money = Money(0L, currency)
    }
}

/**
 * Overflow-checked arithmetic. `java.lang.Math.addExact` exists only on the JVM, so common code needs its own.
 * Silent overflow would turn a huge positive balance into a negative one — unacceptable for money.
 */
internal object CheckedMath {
    fun addExact(a: Long, b: Long): Long {
        val result = a + b
        if (sumOverflowed(a, b, result)) throw ArithmeticException("Long overflow: $a + $b")
        return result
    }

    /** Both operands have the same sign and the sum's sign differs. */
    private fun sumOverflowed(a: Long, b: Long, sum: Long): Boolean = (a xor sum) and (b xor sum) < 0

    fun multiplyExact(a: Long, b: Long): Long {
        if (a == 0L || b == 0L) return 0L
        val result = a * b
        if (result / b != a || (a == -1L && b == Long.MIN_VALUE) || (b == -1L && a == Long.MIN_VALUE)) {
            throw ArithmeticException("Long overflow: $a * $b")
        }
        return result
    }

    fun negateExact(a: Long): Long {
        if (a == Long.MIN_VALUE) throw ArithmeticException("Long overflow: -($a)")
        return -a
    }
}
