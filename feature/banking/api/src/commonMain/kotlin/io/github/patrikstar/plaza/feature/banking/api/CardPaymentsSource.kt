package io.github.patrikstar.plaza.feature.banking.api

import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/**
 * Banking's card payments as other mini-apps see them (ADR-029): read-only, ids as plain strings. The Budget imports
 * from it.
 */
public fun interface CardPaymentsSource {
    /** Payments by any of my cards dated [from]..[to] (both included, the device's time zone), newest first. */
    public fun observeCardPayments(from: LocalDate, to: LocalDate): Flow<List<CardPayment>>
}

/**
 * Money spent with a card, in its account's currency.
 *
 * @property id stable: the same payment always has the same id, so it is imported once.
 * @property categoryKey what the merchant sells, as one of the Budget's preset keys (`groceries`, `dining`, …);
 *   `null` when unknown.
 * @property cardLast4 the card's last four digits, to tell two cards apart.
 */
public data class CardPayment(
    val id: String,
    val merchant: String,
    val amount: Money,
    val date: LocalDate,
    val categoryKey: String?,
    val cardLast4: String,
) {
    init {
        require(amount.isPositive) { "A payment is positive, was $amount" }
    }
}
