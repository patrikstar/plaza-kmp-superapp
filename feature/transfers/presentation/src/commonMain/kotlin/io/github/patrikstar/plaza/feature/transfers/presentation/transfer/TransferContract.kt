package io.github.patrikstar.plaza.feature.transfers.presentation.transfer

import io.github.patrikstar.plaza.core.presentation.format.AmountInputError

/**
 * A transfer between my accounts (ADR-029). While the amount is valid the form shows what arrives ([receive], with
 * [rate] when the currencies differ) or why it can't be sent ([error]). [amountError] appears only after the user
 * touched the field.
 */
public data class TransferUiState(
    val isLoading: Boolean = true,
    val accounts: List<AccountOption> = emptyList(),
    val fromId: String? = null,
    val toId: String? = null,
    val amount: String = "",
    val amountError: AmountInputError? = null,
    val currencyCode: String = "",
    val isQuoting: Boolean = false,
    val receive: String? = null,
    /** `1 UAH = 0.0206 EUR`, only when the currencies differ. */
    val rate: String? = null,
    /** The bank refused the quote: its rate is out of date. The one shown now is new. */
    val isRateChanged: Boolean = false,
    val error: TransferError? = null,
    val canSend: Boolean = false,
) {
    /** The accounts the money can go to: every one but the source. */
    val targets: List<AccountOption> get() = accounts.filter { it.id != fromId }
}

/** An account to pick, with its formatted [balance]. */
public data class AccountOption(
    val id: String,
    val name: String,
    val balance: String,
    val currencyCode: String,
)

public enum class TransferError {
    InsufficientFunds,
    AmountTooSmall,

    /** The rate couldn't be loaded: the server can't be reached. */
    RateUnavailable,
}

public sealed interface TransferIntent {
    public data class FromSelected(val accountId: String) : TransferIntent

    public data class ToSelected(val accountId: String) : TransferIntent

    public data class AmountChanged(val amount: String) : TransferIntent

    public data object SendClicked : TransferIntent

    public data object CloseClicked : TransferIntent
}

public sealed interface TransferEffect
