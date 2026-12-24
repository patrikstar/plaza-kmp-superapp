package io.github.patrikstar.plaza.server.transfers

import io.github.patrikstar.plaza.feature.transfers.contract.RecipientAccountDto
import io.github.patrikstar.plaza.server.common.BankNumbers
import io.github.patrikstar.plaza.server.common.parseUuid
import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Iban
import io.github.patrikstar.plaza.shared.kernel.Money
import java.util.UUID
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The numbers of ADR-030 and ADR-036 in one place; what a request may contain is in `TransfersRules`. */
internal object TransferRules {
    const val CODE_LENGTH = 6
    val CODE_LIFETIME = 5.minutes
    const val MAX_FAILED_CODES = 3

    /** How long another bank takes with a payment. */
    val SETTLEMENT_TIME = 3.seconds

    fun needsCode(amount: Money): Boolean = when (amount.currency) {
        Currency.UAH -> amount.amountMinor >= 10_000_00
        else -> amount.amountMinor >= 250_00
    }
}

/** Where money goes, as it is stored: a kind of [RecipientAccountDto] and a valid value of that kind. */
internal data class RecipientNumber(val kind: String, val value: String) {

    /** The user who gets the money; `null` when it goes to an account by its number. */
    val personId: UUID? get() = if (kind == RecipientAccountDto.KIND_PERSON) UUID.fromString(value) else null

    /** In this bank: somebody must have it. */
    val isPlaza: Boolean
        get() = when (kind) {
            RecipientAccountDto.KIND_IBAN -> BankNumbers.isOwnIban(value)
            RecipientAccountDto.KIND_CARD -> BankNumbers.isOwnCard(value)
            else -> true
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
        /** `null` when the number is wrong: a typo is caught by its check digits. */
        fun of(account: RecipientAccountDto): RecipientNumber? = when (account.kind) {
            RecipientAccountDto.KIND_IBAN -> Iban.parse(account.value)?.let { RecipientNumber(account.kind, it.value) }
            RecipientAccountDto.KIND_CARD ->
                account.value
                    .takeIf { it.length == CARD_LENGTH && CardNumber.isLuhnValid(it) }
                    ?.let { RecipientNumber(account.kind, it) }
            // Written in one way, whatever way it came in: a repeated payment is compared with the first.
            RecipientAccountDto.KIND_PERSON ->
                parseUuid(account.value)?.let { RecipientNumber(account.kind, it.toString()) }
            else -> null
        }

        private const val CARD_LENGTH = 16
    }
}
