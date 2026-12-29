package io.github.patrikstar.plaza.server.accounts

import io.github.patrikstar.plaza.server.common.BankNumbers
import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Iban
import io.github.patrikstar.plaza.shared.kernel.Money
import java.util.random.RandomGenerator

internal const val CARD_YEARS = 4L

/** The other side of what the bank gives. */
internal const val BANK_NAME = "Plaza Bank"

/** Of the first account; opening more gives nothing, or anybody could make money by it. */
internal fun welcomeBonus(currency: Currency): Money = when (currency) {
    Currency.UAH -> Money(50_000_00, currency)
    else -> Money(1_000_00, currency)
}

/** The usual account of a customer is in hryvnias (ADR-041). */
internal fun firstAccountName(currency: Currency): String =
    if (currency == Currency.UAH) "Regular account" else "Currency account"

/** Makes the numbers of new accounts and cards. */
internal class PlazaNumbers(private val random: RandomGenerator) {

    fun iban(): String = Iban.of("UA", BankNumbers.BANK_CODE + digits(ACCOUNT_DIGITS)).value

    /** @param network one of `AccountsRules.CARD_NETWORKS`. */
    fun card(network: String): String =
        CardNumber.of(BankNumbers.CARD_PREFIXES.getValue(network) + digits(CARD_DIGITS)).digits

    fun digits(count: Int): String = buildString { repeat(count) { append(random.nextInt(10)) } }

    private companion object {
        const val ACCOUNT_DIGITS = 19
        const val CARD_DIGITS = 9
    }
}
