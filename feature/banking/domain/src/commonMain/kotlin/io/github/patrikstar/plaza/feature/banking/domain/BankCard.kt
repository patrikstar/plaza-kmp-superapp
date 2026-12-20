package io.github.patrikstar.plaza.feature.banking.domain

public data class CardId(val value: String)

/**
 * A payment card of an account (ADR-029). Simulated: the number, expiry and [cvv] are demo values.
 *
 * @property isFrozen a frozen card declines payments until it is unfrozen; the account keeps working.
 */
public data class BankCard(
    val id: CardId,
    val accountId: AccountId,
    val network: CardNetwork,
    val number: CardNumber,
    val expiry: CardExpiry,
    val cvv: String,
    val holder: String,
    val isFrozen: Boolean,
) {
    init {
        require(cvv.length == CVV_LENGTH && cvv.all { it in '0'..'9' }) { "A CVV is $CVV_LENGTH digits" }
    }

    private companion object {
        const val CVV_LENGTH = 3
    }
}

/** [key] is stored: never renamed once released. */
public enum class CardNetwork(public val key: String) {
    Visa("visa"),
    Mastercard("mastercard"),
    ;

    public companion object {
        /** `null` for a key from a newer app version. */
        public fun byKey(key: String): CardNetwork? = entries.firstOrNull { it.key == key }
    }
}

/**
 * A card number (PAN): 16 digits that pass the Luhn check, the checksum every card number carries, so a mistyped digit
 * is caught before anything is sent. Shown masked by default ([masked]); the full number only on request.
 */
public data class CardNumber(val digits: String) {
    init {
        require(digits.length == LENGTH && digits.all { it in '0'..'9' }) { "A card number is $LENGTH digits" }
        require(isLuhnValid(digits)) { "Not a valid card number (Luhn)" }
    }

    public val last4: String get() = digits.takeLast(LAST_DIGITS)

    /** `•••• 4821`: enough to tell my cards apart, nothing to pay with. */
    public val masked: String get() = "$MASK $last4"

    /** `4149 5012 3456 4821`: groups of four, as printed on the card. */
    public val grouped: String get() = digits.chunked(GROUP).joinToString(" ")

    override fun toString(): String = masked

    public companion object {
        private const val LENGTH = 16
        private const val LAST_DIGITS = 4
        private const val GROUP = 4
        private const val MASK = "••••"

        /**
         * The Luhn checksum: from the right, every second digit is doubled (minus 9 when above 9); a valid number's
         * sum is a multiple of 10.
         */
        public fun isLuhnValid(digits: String): Boolean {
            if (digits.isEmpty() || digits.any { it !in '0'..'9' }) return false
            val sum = digits.reversed().withIndex().sumOf { (index, char) ->
                val digit = char - '0'
                if (index % 2 == 1) (digit * 2).let { if (it > 9) it - 9 else it } else digit
            }
            return sum % 10 == 0
        }
    }
}

/** The last month the card works, [month] `1..12`. */
public data class CardExpiry(val month: Int, val year: Int) {
    init {
        require(month in 1..12) { "No month $month" }
    }
}
