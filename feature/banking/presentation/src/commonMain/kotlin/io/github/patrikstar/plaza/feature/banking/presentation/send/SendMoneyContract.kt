package io.github.patrikstar.plaza.feature.banking.presentation.send

import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.banking.presentation.transfer.AccountOption

/**
 * Sending money to another person (ADR-030), in three steps on one screen: the [SendStep.Form] (who, from which
 * account, how much), the [SendStep.Review] of what will happen, and the [SendStep.Code] a large amount needs.
 *
 * The recipient is a kept one ([selectedRecipientId]) or typed in ([name], [account]); [people] from my Split groups
 * fill the name in. A payment that comes from Split or Chat ([isAmountFixed]) has its amount and currency fixed: only the
 * account and the recipient's details can change. Errors appear after the user touched a field or pressed Continue.
 */
public data class SendMoneyUiState(
    val isLoading: Boolean = true,
    val step: SendStep = SendStep.Form,
    val recipients: List<RecipientOption> = emptyList(),
    val people: List<PersonOption> = emptyList(),
    val selectedRecipientId: String? = null,
    val name: String = "",
    val nameError: Boolean = false,
    val account: String = "",
    val accountError: AccountInputError? = null,
    val saveRecipient: Boolean = true,
    val accounts: List<AccountOption> = emptyList(),
    val fromId: String? = null,
    val amount: String = "",
    val amountError: AmountInputError? = null,
    val currencyCode: String = "",
    val purpose: String? = null,
    val isAmountFixed: Boolean = false,
    /** The fixed amount, formatted; [amount] holds it as typed input. */
    val fixedAmount: String? = null,
    val formError: SendError? = null,
    val review: PaymentReview? = null,
    val code: String = "",
    val codeLength: Int = 0,
    val codeError: PaymentCodeError? = null,
    val isSending: Boolean = false,
) {
    val isNewRecipient: Boolean get() = selectedRecipientId == null
}

public enum class SendStep {
    Form,
    Review,
    Code,
}

/** A kept recipient: [account] is short (`UA21 … 6001`, `•••• 4821`). */
public data class RecipientOption(
    val id: String,
    val name: String,
    val account: String,
    val isCard: Boolean,
)

/** Someone from my Split groups, with one of the groups they are in. */
public data class PersonOption(
    val name: String,
    val groupName: String,
)

public enum class AccountInputError {
    Required,

    /** Neither a valid IBAN nor a valid card number (checksums included). */
    Invalid,

    /** A valid IBAN whose country doesn't take the account's currency. */
    WrongCurrency,
}

public enum class SendError {
    InsufficientFunds,

    /** A fixed amount in a currency none of my accounts holds. */
    NoAccountInCurrency,

    /** The number is of an account in Plaza, and nobody has it. */
    RecipientNotFound,

    /** The recipient's account in Plaza is in another currency. */
    RecipientCurrency,

    /** The recipient is the account it is sent from. */
    SameAccount,
}

public enum class PaymentCodeError {
    Invalid,

    /** Too old, or three wrong tries: a new code is needed. */
    Expired,
}

/** What the payment will do, formatted. */
public data class PaymentReview(
    val recipientName: String,
    val recipientAccount: String,
    val fromAccountName: String,
    val amount: String,
    val purpose: String?,
    val needsCode: Boolean,
)

public sealed interface SendMoneyIntent {
    public data class RecipientSelected(val recipientId: String) : SendMoneyIntent

    /** Fills the name in from Split; the account number is still typed. */
    public data class PersonSelected(val name: String) : SendMoneyIntent

    public data object NewRecipientClicked : SendMoneyIntent

    public data class NameChanged(val name: String) : SendMoneyIntent

    public data class AccountChanged(val account: String) : SendMoneyIntent

    public data class SaveRecipientChanged(val save: Boolean) : SendMoneyIntent

    public data class FromSelected(val accountId: String) : SendMoneyIntent

    public data class AmountChanged(val amount: String) : SendMoneyIntent

    public data object ContinueClicked : SendMoneyIntent

    /** On the review: send, or ask for the code first. */
    public data object SendClicked : SendMoneyIntent

    /** Sends by itself once all the digits are in. */
    public data class CodeChanged(val code: String) : SendMoneyIntent

    public data object NewCodeClicked : SendMoneyIntent

    /** One step back; from the form, leaves the screen. */
    public data object BackClicked : SendMoneyIntent
}

public sealed interface SendMoneyEffect
