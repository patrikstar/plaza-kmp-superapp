package io.github.patrikstar.plaza.feature.chat.presentation.navigation

import io.github.patrikstar.plaza.shared.kernel.Money

/**
 * Sends money to the person I am writing with (ADR-031): opens Banking's send screen, filled in. Chat knows no other
 * feature's screens (ADR-004): the app graph implements this. The payment's card comes back through its [ChatPayment.reference].
 */
public fun interface PayFromChat {
    public fun open(payment: ChatPayment)
}

/** @property recipientAccount an IBAN or a card number; `null` when it has to be typed. */
public data class ChatPayment(
    val recipientName: String,
    val recipientAccount: String?,
    val amount: Money,
    val reference: String,
)
