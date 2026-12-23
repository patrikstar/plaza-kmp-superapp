package io.github.patrikstar.plaza.feature.banking.presentation

import io.github.patrikstar.plaza.feature.banking.domain.BankCard
import io.github.patrikstar.plaza.feature.banking.domain.CardExpiry

/**
 * A card as the UI draws it. [networkKey] (`visa`, `mastercard`) picks the card's colors and the network's name.
 * [number] and [cvv] are masked (`•••• 4821`, `•••`) unless the details are shown.
 * [name] is what its owner calls it, `null` without one.
 */
public data class CardFace(
    val id: String,
    val networkKey: String,
    val number: String,
    val expiry: String,
    val cvv: String,
    val holder: String,
    val isFrozen: Boolean,
    val name: String? = null,
)

internal fun BankCard.toFace(isRevealed: Boolean = false): CardFace = CardFace(
    id = id.value,
    networkKey = network.key,
    number = if (isRevealed) number.grouped else number.masked,
    expiry = expiry.formatted(),
    cvv = if (isRevealed) cvv else CVV_MASK,
    holder = holder,
    isFrozen = isFrozen,
    name = name,
)

/** `08/29`, as printed on a card. */
internal fun CardExpiry.formatted(): String =
    "${month.toString().padStart(2, '0')}/${(year % CENTURY).toString().padStart(2, '0')}"

/** `UA90 3052 9929 9000 4149 1234 5678 9`: groups of four, as banks print it. */
internal fun groupIban(iban: String): String = iban.chunked(IBAN_GROUP).joinToString(" ")

/** `UA90 … 6789`: enough to tell my accounts apart in a list. */
internal fun shortIban(iban: String): String = "${iban.take(IBAN_GROUP)} … ${iban.takeLast(IBAN_GROUP)}"

private const val CVV_MASK = "•••"
private const val CENTURY = 100
private const val IBAN_GROUP = 4
