package io.github.patrikstar.plaza.shared.kernel

/**
 * An International Bank Account Number (ISO 13616), as stored: upper case, no spaces. Valid when its country's length
 * fits and the check digits pass mod-97, so a mistyped character is caught before anything is sent (ADR-030).
 */
@ConsistentCopyVisibility
public data class Iban private constructor(val value: String) {

    /** `UA`, `DE`, …: the country of the bank that keeps the account. */
    public val countryCode: String get() = value.take(COUNTRY_LENGTH)

    /** Whether accounts of this country hold [currency]: euro area ones the euro, Ukrainian ones also foreign money. */
    public fun takes(currency: Currency): Boolean = when (countryCode) {
        UKRAINE -> currency in UKRAINIAN_ACCOUNTS
        in EURO_AREA -> currency == Currency.EUR
        else -> false
    }

    /** `UA21 3223 1300 …`: groups of four, as printed. */
    public val grouped: String get() = value.chunked(GROUP).joinToString(" ")

    /** `UA21 … 6001`: enough to recognize it. */
    public val short: String get() = "${value.take(GROUP)} … ${value.takeLast(GROUP)}"

    override fun toString(): String = short

    public companion object {
        private const val COUNTRY_LENGTH = 2
        private const val GROUP = 4
        private const val MOD = 97
        private const val VALID_REMAINDER = 1

        private const val UKRAINE = "UA"
        private val UKRAINIAN_ACCOUNTS = setOf(Currency.UAH, Currency.EUR, Currency.USD)
        private val EURO_AREA = setOf(
            "AT", "BE", "BG", "CY", "DE", "EE", "ES", "FI", "FR", "GR", "HR", "IE", "IT", "LT", "LU", "LV", "MT",
            "NL", "PT", "SI", "SK",
        )

        /**
         * The lengths of the countries Plaza sends to: Ukraine and the euro area for now (ADR-030), plus a few
         * neighbours whose IBANs are valid but take neither currency, so the error says why.
         */
        private val LENGTHS: Map<String, Int> = mapOf(
            "UA" to 29,
            "AT" to 20, "BE" to 16, "BG" to 22, "CY" to 28, "DE" to 22, "EE" to 20, "ES" to 24, "FI" to 18,
            "FR" to 27, "GR" to 27, "HR" to 21, "IE" to 22, "IT" to 27, "LT" to 20, "LU" to 20, "LV" to 21,
            "MT" to 31, "NL" to 18, "PT" to 25, "SI" to 19, "SK" to 24,
            "CH" to 21, "CZ" to 24, "GB" to 22, "PL" to 28,
        )

        /** [country] and [bban] (the domestic part) with the two check digits that make them a valid IBAN. */
        public fun of(country: String, bban: String): Iban {
            val remainder = remainder("${country}00$bban")
            val check = (MOD + VALID_REMAINDER - remainder).toString().padStart(2, '0')
            return requireNotNull(parse("$country$check$bban")) { "Not an IBAN of a known country: $country$bban" }
        }

        /** Spaces and case don't matter: `ua21 3223…` is fine. `null` when it isn't a valid IBAN. */
        public fun parse(input: String): Iban? {
            val value = input.filterNot { it.isWhitespace() }.uppercase()
            val length = LENGTHS[value.take(COUNTRY_LENGTH)] ?: return null
            if (value.length != length || !value.all { it in 'A'..'Z' || it in '0'..'9' }) return null
            if (!value.substring(COUNTRY_LENGTH, COUNTRY_LENGTH + 2).all { it in '0'..'9' }) return null
            return if (remainder(value) == VALID_REMAINDER) Iban(value) else null
        }

        /**
         * Mod-97 of the IBAN with its first four characters moved to the end and letters as numbers (A = 10 …
         * Z = 35), one digit at a time: the whole number has up to 70 digits.
         */
        private fun remainder(value: String): Int {
            val rearranged = value.drop(GROUP) + value.take(GROUP)
            var remainder = 0
            for (char in rearranged) {
                val number = if (char in '0'..'9') char - '0' else char - 'A' + 10
                remainder = if (number < 10) (remainder * 10 + number) % MOD else (remainder * 100 + number) % MOD
            }
            return remainder
        }
    }
}
