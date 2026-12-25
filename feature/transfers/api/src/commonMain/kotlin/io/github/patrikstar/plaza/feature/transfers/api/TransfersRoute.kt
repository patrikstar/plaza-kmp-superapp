package io.github.patrikstar.plaza.feature.transfers.api

import io.github.patrikstar.plaza.core.navigation.ModalRoute
import io.github.patrikstar.plaza.core.navigation.Route

/**
 * The screens and sheets of transfers. Here and not in `presentation`: any feature may open them (ADR-047).
 *
 * Public and sealed, so SKIE makes an exhaustive Swift enum and a new screen without a view breaks the Swift build
 * (ADR-008).
 */
public sealed interface TransfersRoute : Route {
    /** A transfer between my own accounts, from [fromAccountId] (`null`: the first account). */
    public data class BetweenAccounts(val fromAccountId: String? = null) : TransfersRoute, ModalRoute

    /**
     * Money to another person by their account or card number (ADR-030). Another mini-app may fill it in: Split pays a debt
     * with [recipientName], a fixed [amount], a [purpose] to show and a [reference] it is told about on completion
     * ([CompletedPaymentHandler]).
     */
    public data class SendMoney(
        val recipientName: String? = null,
        val amount: FixedAmount? = null,
        val purpose: String? = null,
        val reference: String? = null,
        val fromAccountId: String? = null,
    ) : TransfersRoute

    /** A payment to another person and its status, which follows the recipient's bank. */
    public data class PaymentDetails(val paymentId: String) : TransfersRoute

    /** Sends money to another user of Plaza, or asks them for it: no account number is needed. */
    public data class WithPerson(val personId: String, val personName: String) : TransfersRoute, ModalRoute

    /** Pays the request [transferId], in which another user asked me for money. */
    public data class PayRequest(
        val transferId: String,
        val personId: String,
        val personName: String,
    ) : TransfersRoute, ModalRoute
}

/** An amount that can't be changed on the send screen, as plain values: routes stay simple to save and to map. */
public data class FixedAmount(
    val minor: Long,
    val currencyCode: String,
    val fractionDigits: Int,
)
