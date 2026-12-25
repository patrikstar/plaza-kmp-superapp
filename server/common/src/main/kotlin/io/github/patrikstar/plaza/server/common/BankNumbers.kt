package io.github.patrikstar.plaza.server.common

import io.github.patrikstar.plaza.shared.kernel.Currency

/** How the numbers of this bank begin: `server:accounts` makes them, `server:transfers` recognizes them. */
object BankNumbers {
    /** Not a code of a real Ukrainian bank. */
    const val BANK_CODE: String = "999999"

    /** By card network. Made up, but each starts like the numbers of its network. */
    val CARD_PREFIXES: Map<String, String> = mapOf("visa" to "400099", "mastercard" to "555599")

    fun isOwnIban(iban: String): Boolean = iban.startsWith(BANK_CODE, startIndex = AFTER_CHECK_DIGITS)

    fun isOwnCard(number: String): Boolean = CARD_PREFIXES.values.any(number::startsWith)

    /** After the country and the check digits. */
    private const val AFTER_CHECK_DIGITS = 4
}

/** For a code of `AccountsRules.CURRENCIES`: all of them have two digits. */
fun bankCurrency(code: String): Currency = Currency(code, fractionDigits = 2)
