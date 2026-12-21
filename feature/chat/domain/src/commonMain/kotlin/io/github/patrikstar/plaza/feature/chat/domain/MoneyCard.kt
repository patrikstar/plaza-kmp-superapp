package io.github.patrikstar.plaza.feature.chat.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

/** Money in a message (ADR-031). The money itself moves in Banking; the card shows how far it got. */
public data class MoneyCard(
    val kind: MoneyCardKind,
    val amount: Money,
    val status: MoneyCardStatus,
) {
    init {
        require(amount.isPositive) { "A card has a positive amount, was $amount" }
        require(kind == MoneyCardKind.Request || status != MoneyCardStatus.Open) { "Only a request can be unpaid" }
    }

    public companion object {
        /** What can be sent and asked for. */
        public val Currencies: List<Currency> = listOf(Currency.UAH, Currency.EUR)
    }
}

/** [key] is stored: never renamed once released. */
public enum class MoneyCardKind(public val key: String) {
    /** The message's author pays the other person. */
    Transfer("transfer"),

    /** The message's author asks the other person to pay. */
    Request("request"),
    ;

    public companion object {
        public fun byKey(key: String): MoneyCardKind? = entries.firstOrNull { it.key == key }
    }
}

/** [key] is stored: never renamed once released. */
public enum class MoneyCardStatus(public val key: String) {
    /** A request nobody has paid yet. */
    Open("open"),

    /** Taken from the payer's account; the recipient's bank hasn't answered yet. */
    Pending("pending"),
    Completed("completed"),

    /** The recipient's bank sent the money back. A request can be paid again. */
    Rejected("rejected"),
    ;

    public companion object {
        public fun byKey(key: String): MoneyCardStatus? = entries.firstOrNull { it.key == key }
    }
}
