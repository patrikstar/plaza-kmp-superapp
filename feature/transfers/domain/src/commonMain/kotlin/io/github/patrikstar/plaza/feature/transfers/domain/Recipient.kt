package io.github.patrikstar.plaza.feature.transfers.domain

import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Iban

/**
 * Where money to another person goes (ADR-030): a bank account by its IBAN, a card by its number, or a user of
 * Plaza by id: the server finds their account, and nobody sees its number (ADR-047).
 */
public sealed interface RecipientAccount {
    /** `UA21 … 6001`, `•••• 4821`, or the bank's name for a user of Plaza. */
    public val short: String

    /** Whether this account can take [currency]: a card takes any; an IBAN what its country's accounts hold. */
    public fun accepts(currency: Currency): Boolean

    public data class BankAccount(val iban: Iban) : RecipientAccount {
        override val short: String get() = iban.short

        override fun accepts(currency: Currency): Boolean = iban.takes(currency)
    }

    public data class Card(val number: CardNumber) : RecipientAccount {
        override val short: String get() = number.masked

        override fun accepts(currency: Currency): Boolean = true
    }

    public data class Person(val userId: String) : RecipientAccount {
        override val short: String get() = "Plaza"

        /** The server knows which accounts they have. */
        override fun accepts(currency: Currency): Boolean = true
    }

    public companion object {
        /**
         * An IBAN when [input] starts with letters, a card number when it is digits; spaces don't matter. `null` when
         * it is neither, or fails its checksum (mod-97, Luhn).
         */
        public fun parse(input: String): RecipientAccount? {
            val compact = input.filterNot { it.isWhitespace() || it == '-' }
            if (compact.isEmpty()) return null
            return if (compact.all { it in '0'..'9' }) {
                compact.takeIf { CardNumber.isLuhnValid(it) && it.length == CARD_LENGTH }?.let { Card(CardNumber(it)) }
            } else {
                Iban.parse(compact)?.let(::BankAccount)
            }
        }

        private const val CARD_LENGTH = 16
    }
}

public data class RecipientId(val value: String)

/** Someone I sent money to and kept for next time (ADR-030). */
public data class Recipient(
    val id: RecipientId,
    val name: String,
    val account: RecipientAccount,
)

/** Rules for the name a payment goes to. */
public object RecipientName {
    public const val MAX_LENGTH: Int = 70

    private val spaces = Regex("\\s+")

    /** Trimmed, runs of spaces made one; `null` when blank or longer than [MAX_LENGTH]. */
    public fun normalize(input: String): String? =
        input.trim().replace(spaces, " ").takeIf { it.isNotEmpty() && it.length <= MAX_LENGTH }
}
