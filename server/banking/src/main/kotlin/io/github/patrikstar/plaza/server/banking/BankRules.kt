package io.github.patrikstar.plaza.server.banking

import io.github.patrikstar.plaza.feature.banking.contract.RecipientAccountDto
import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Iban
import io.github.patrikstar.plaza.shared.kernel.Money
import java.util.random.RandomGenerator
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The numbers of ADR-030 and ADR-036 in one place; what a request may contain is in `BankingRules`. */
internal object BankRules {
    const val CODE_LENGTH = 6
    val CODE_LIFETIME = 5.minutes
    const val MAX_FAILED_CODES = 3

    /** How long another bank takes with a payment. */
    val SETTLEMENT_TIME = 3.seconds

    const val CARD_YEARS = 4L

    /** Of the first account; opening more gives nothing, or anybody could make money by it. */
    fun welcomeBonus(currency: Currency): Money = when (currency) {
        Currency.UAH -> Money(50_000_00, currency)
        else -> Money(1_000_00, currency)
    }

    fun needsCode(amount: Money): Boolean = when (amount.currency) {
        Currency.UAH -> amount.amountMinor >= 10_000_00
        else -> amount.amountMinor >= 250_00
    }
}

/** For a code that is one of `BankingRules.CURRENCIES`. */
internal fun bankCurrency(code: String): Currency = Currency(code, fractionDigits = 2)

/** A recipient's account as it is stored: a kind of [RecipientAccountDto] and a valid number of that kind. */
internal data class RecipientNumber(val kind: String, val value: String) {

    /** In this bank: somebody must have it. */
    val isPlaza: Boolean
        get() = when (kind) {
            RecipientAccountDto.KIND_IBAN -> value.startsWith(PlazaNumbers.BANK_CODE, startIndex = IBAN_BANK_CODE)
            else -> PlazaNumbers.CARD_PREFIXES.values.any(value::startsWith)
        }

    /** For an account in another bank: a card takes any currency, an IBAN what its country's accounts hold. */
    fun takes(currency: Currency): Boolean =
        kind == RecipientAccountDto.KIND_CARD || Iban.parse(value)?.takes(currency) == true

    /**
     * Other banks are simulated. As in payment sandboxes, the number decides what happens: with four zeros at its end the
     * account is closed, and the payment comes back.
     */
    val isClosedInSandbox: Boolean get() = !isPlaza && value.endsWith("0000")

    companion object {
        /** After the country and the check digits. */
        private const val IBAN_BANK_CODE = 4

        /** `null` when the number is wrong: a typo is caught by its check digits. */
        fun of(account: RecipientAccountDto): RecipientNumber? = when (account.kind) {
            RecipientAccountDto.KIND_IBAN -> Iban.parse(account.value)?.let { RecipientNumber(account.kind, it.value) }
            RecipientAccountDto.KIND_CARD ->
                account.value
                    .takeIf { it.length == CARD_LENGTH && CardNumber.isLuhnValid(it) }
                    ?.let { RecipientNumber(account.kind, it) }
            else -> null
        }

        private const val CARD_LENGTH = 16
    }
}

/** Makes the numbers of new accounts and cards. */
internal class PlazaNumbers(private val random: RandomGenerator) {

    fun iban(): String = Iban.of("UA", BANK_CODE + digits(ACCOUNT_DIGITS)).value

    /** @param network one of `BankingRules.CARD_NETWORKS`. */
    fun card(network: String): String =
        CardNumber.of(CARD_PREFIXES.getValue(network) + digits(CARD_DIGITS)).digits

    fun digits(count: Int): String = buildString { repeat(count) { append(random.nextInt(10)) } }

    companion object {
        /** Not a code of a real Ukrainian bank. */
        const val BANK_CODE = "999999"

        /** Made up, but each starts like the numbers of its network. */
        val CARD_PREFIXES = mapOf("visa" to "400099", "mastercard" to "555599")
        private const val ACCOUNT_DIGITS = 19
        private const val CARD_DIGITS = 9
    }
}
