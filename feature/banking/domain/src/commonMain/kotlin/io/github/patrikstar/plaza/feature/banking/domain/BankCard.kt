package io.github.patrikstar.plaza.feature.banking.domain

import io.github.patrikstar.plaza.shared.kernel.CardNumber

public data class CardId(val value: String)

/**
 * A payment card of an account (ADR-029). Simulated: no real bank knows its number.
 *
 * @property isFrozen a frozen card declines payments until it is unfrozen; the account keeps working.
 * @property name what I call it, to tell the cards of an account apart; `null` for a card without a name.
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
    val name: String? = null,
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

/** The last month the card works, [month] `1..12`. */
public data class CardExpiry(val month: Int, val year: Int) {
    init {
        require(month in 1..12) { "No month $month" }
    }
}
