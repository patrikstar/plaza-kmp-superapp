package io.github.patrikstar.plaza.shared.kernel

/**
 * An ISO 4217 currency. [fractionDigits] says how many minor units make a major one (UAH/EUR: 2 -> kopiyky/cents).
 *
 * A data class, not an enum: the set of currencies comes from the server and grows without an app update.
 * A data class, not a `value class`: value classes are exported to Swift as their underlying type and lose
 * their name — `Currency` stays a real type on iOS.
 */
public data class Currency(
    val code: String,
    val fractionDigits: Int,
) {
    init {
        require(code.length == 3 && code.all { it in 'A'..'Z' }) { "Not an ISO 4217 code: '$code'" }
        require(fractionDigits in 0..4) { "Unsupported fraction digits: $fractionDigits" }
    }

    override fun toString(): String = code

    public companion object {
        public val UAH: Currency = Currency("UAH", 2)
        public val EUR: Currency = Currency("EUR", 2)
        public val USD: Currency = Currency("USD", 2)
    }
}

/** For a code of `AccountsRules.CURRENCIES`, the only ones the bank has money in: all of them have two digits. */
public fun bankCurrency(code: String): Currency = Currency(code, fractionDigits = 2)
