package io.github.patrikstar.plaza.shared.kernel

/**
 * An international phone number as it is stored: a plus and digits only (E.164), `+380501234567`. For a [Country] of
 * Plaza the length is that country's; for any other only the limits every number has (ADR-044): people keep their number when
 * they move. Whether it is in use isn't checked.
 */
@ConsistentCopyVisibility
public data class PhoneNumber private constructor(val value: String) {

    /** `+380 50 123 45 67` */
    public val formatted: String get() = format(value)

    /** Personal data must not get into a log. */
    override fun toString(): String = "PhoneNumber"

    public companion object {
        private const val SEPARATORS = "()-./"
        private const val TRUNK_PREFIX = "0"
        private val E164 = Regex("[1-9][0-9]{7,14}")

        /**
         * However it is typed: `+38 (050) 123-45-67`, `00380…`, or without a country code, which is then [home]'s. `null`
         * when it can't be a phone number.
         */
        public fun parse(input: String, home: Country? = null): PhoneNumber? {
            val typed = input.filterNot { it.isWhitespace() || it in SEPARATORS }
            val digits = when {
                typed.startsWith("+") -> typed.drop(1)
                typed.startsWith("00") -> typed.drop(2)
                home != null -> home.dialCode + typed
                else -> return null
            }
            if (!E164.matches(digits)) return null
            val country = countryOf(digits) ?: return PhoneNumber("+$digits")
            val national = digits.removePrefix(country.dialCode).withoutTrunkPrefix(country)
            return if (national.length in country.nationalDigits) {
                PhoneNumber("+${country.dialCode}$national")
            } else {
                null
            }
        }

        /**
         * [input] with spaces where people expect them, also while it is still being typed: nothing but spaces is added. What
         * doesn't start with the code of a [Country] stays as it is.
         */
        public fun format(input: String): String {
            val digits = input.removePrefix("+")
            val country = countryOf(digits)
            if (!input.startsWith("+") || country == null) return input
            var rest = digits.removePrefix(country.dialCode)
            val groups = buildList {
                add("+${country.dialCode}")
                country.phoneGroups.dropLast(1).forEach { size ->
                    add(rest.take(size))
                    rest = rest.drop(size)
                }
                // Some countries have longer numbers, too: the last group takes what is left.
                add(rest)
            }
            return groups.filter { it.isNotEmpty() }.joinToString(" ")
        }

        /** Nothing but a country code, which the app may have filled in itself. */
        public fun isOnlyDialCode(input: String): Boolean =
            input.startsWith("+") && Country.entries.any { it.dialCode == input.drop(1).trim() }

        /** No code is the beginning of another. */
        private fun countryOf(digits: String): Country? =
            Country.entries.firstOrNull { digits.startsWith(it.dialCode) }

        /** Dialled inside the country, never after its code; in Italy the zero is a part of the number. */
        private fun String.withoutTrunkPrefix(country: Country): String =
            if (country == Country.IT) this else removePrefix(TRUNK_PREFIX)
    }
}
