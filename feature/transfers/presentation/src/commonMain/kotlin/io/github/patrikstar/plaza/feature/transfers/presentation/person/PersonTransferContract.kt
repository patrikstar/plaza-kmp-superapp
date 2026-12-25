package io.github.patrikstar.plaza.feature.transfers.presentation.person

import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.transfers.api.TransfersRoute
import io.github.patrikstar.plaza.feature.transfers.presentation.send.PaymentCodeError
import io.github.patrikstar.plaza.feature.transfers.presentation.transfer.AccountOption

/**
 * What the sheet is opened for: money to or from a user of Plaza, the request [requestId] of theirs to pay, or what they
 * sell ([held]).
 */
public data class PersonTransfer(
    val personId: String,
    val personName: String,
    val requestId: String? = null,
    val held: TransfersRoute.PayHeld? = null,
)

/**
 * Money between me and another user of Plaza (ADR-047): a sheet over whatever opened it. The form, then the code a large
 * amount needs ([isCodeStep]). Without a connection nothing is sent, and the sheet stays and says so ([isOffline]).
 */
public data class PersonTransferUiState(
    val personName: String,
    val isLoading: Boolean = true,
    /** Of the request or the purchase being paid, formatted; `null`: any amount can be sent, or asked for. */
    val askedAmount: String? = null,
    /** What I buy: the money is held until I have it. */
    val purchase: String? = null,
    /** Mine: the money leaves the chosen one, or arrives there when I ask for it. */
    val accounts: List<AccountOption> = emptyList(),
    val accountId: String? = null,
    val amount: String = "",
    val amountError: AmountInputError? = null,
    val currencyCode: String = "",
    val error: PersonTransferError? = null,
    val isOffline: Boolean = false,
    val isCodeStep: Boolean = false,
    val code: String = "",
    val codeLength: Int = 0,
    val codeError: PaymentCodeError? = null,
    val isSending: Boolean = false,
) {
    val canSend: Boolean get() = !isSending && error == null

    /** Asking needs no money on the account. */
    val canRequest: Boolean
        get() = !isSending && askedAmount == null &&
            (error == null || error == PersonTransferError.InsufficientFunds)
}

public enum class PersonTransferError {
    InsufficientFunds,

    /** I have no account at all. */
    NoAccount,

    /** None of my accounts is in the currency I am asked for. */
    NoAccountInCurrency,

    /** The other person has no account in the currency. */
    PersonCurrency,

    /** The request was paid, declined or cancelled meanwhile. */
    RequestClosed,

    /** Somebody else has bought it, or its price has changed. */
    NotForSale,
}

public sealed interface PersonTransferIntent {
    public data class AccountSelected(val accountId: String) : PersonTransferIntent

    public data class AmountChanged(val amount: String) : PersonTransferIntent

    /** Sends the money, or asks for the code first. */
    public data object SendClicked : PersonTransferIntent

    /** Asks the other person for the amount. */
    public data object RequestClicked : PersonTransferIntent

    /** Sends by itself once all the digits are in. */
    public data class CodeChanged(val code: String) : PersonTransferIntent

    public data object NewCodeClicked : PersonTransferIntent

    public data object CloseClicked : PersonTransferIntent
}

public sealed interface PersonTransferEffect
