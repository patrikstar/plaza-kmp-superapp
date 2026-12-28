package io.github.patrikstar.plaza.feature.split.presentation.expenseform

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError

/**
 * Field errors appear only after the user touched the field or tried to save, so an empty form doesn't open in red;
 * [canSave] reflects the real validity from the start.
 */
public data class ExpenseFormUiState(
    val isLoading: Boolean = true,
    /** Editing an existing expense: the UI shows "Edit expense" and offers Delete. */
    val isEditing: Boolean = false,
    val title: String = "",
    val titleError: TitleError? = null,
    val titleMaxLength: Int = TITLE_MAX_LENGTH,
    val amount: String = "",
    val amountError: AmountInputError? = null,
    val currencyCode: String = "",
    /** Me first, then by name. Each is a payer option and a participant toggle. */
    val members: List<ParticipantItem> = emptyList(),
    val payerId: String = "",
    val participantsError: ParticipantsError? = null,
    val splitMode: SplitMode = SplitMode.Equal,
    /** What is left to assign (or assigned too much) in [SplitMode.Exact] and [SplitMode.Percent]; `null` when even. */
    val splitRemainder: SplitRemainder? = null,
    val canSave: Boolean = false,
    /** Set when a payment of the bank filled the form in (ADR-054). */
    val bankPayment: BankPaymentUi? = null,
) {
    public companion object {
        public const val TITLE_MAX_LENGTH: Int = 60
    }
}

/** What was paid: [amount] is formatted, in the account's currency. */
public data class BankPaymentUi(val amount: String, val conversion: PaymentConversion)

public enum class PaymentConversion {
    /** The group has the same currency. */
    NotNeeded,

    /** The form's amount is what the payment is worth today. */
    TodaysRate,

    /** The rate can't be had now: the user types the amount. */
    NoRate,
}

/**
 * [isMe]: the UI shows a localized "You" instead of [name].
 *
 * @property value what the user typed for this participant in [SplitMode.Exact] (an amount), [SplitMode.Shares]
 *   (a whole number) or [SplitMode.Percent] (a percentage); unused in [SplitMode.Equal].
 * @property share the participant's resulting share, formatted ("₴ 75,00"), once the split is valid.
 */
public data class ParticipantItem(
    val id: String,
    val name: String,
    val isMe: Boolean,
    val isParticipant: Boolean,
    val value: String = "",
    val valueError: SplitValueError? = null,
    val share: String? = null,
)

/** How the amount is shared (ADR-019). */
public enum class SplitMode {
    Equal,
    Exact,
    Shares,
    Percent,
}

/** [code]: ADR-009 field validation code. */
public enum class SplitValueError(public val code: String) {
    Required("validation.required"),
    InvalidFormat("validation.invalid_format"),
    OutOfRange("validation.out_of_range"),
}

/** [amount] is formatted and unsigned: "₴ 20,00" or "12.5" (percent). The UI says "left" or "over". */
public sealed interface SplitRemainder {
    public val isOver: Boolean

    public data class Amount(val amount: String, override val isOver: Boolean) : SplitRemainder

    public data class Percent(val percent: String, override val isOver: Boolean) : SplitRemainder
}

/** [code]: ADR-009 field validation code. */
public enum class TitleError(public val code: String) {
    Required("validation.required"),
    TooLong("validation.too_long"),
}

/** [code]: ADR-009 field validation code. */
public enum class ParticipantsError(public val code: String) {
    NoneSelected("validation.required"),
}

public sealed interface ExpenseFormIntent {
    public data class TitleChanged(val title: String) : ExpenseFormIntent
    public data class AmountChanged(val amount: String) : ExpenseFormIntent
    public data class PayerSelected(val memberId: String) : ExpenseFormIntent
    public data class ParticipantToggled(val memberId: String) : ExpenseFormIntent
    public data class SplitModeSelected(val mode: SplitMode) : ExpenseFormIntent
    public data class SplitValueChanged(val memberId: String, val value: String) : ExpenseFormIntent
    public data object SaveClicked : ExpenseFormIntent

    public data object CloseClicked : ExpenseFormIntent

    /** Asks first: opens [ExpenseFormDialog.ConfirmDelete]. */
    public data object DeleteClicked : ExpenseFormIntent

    /** The confirm button of [ExpenseFormDialog.ConfirmDelete]; closes the dialog. */
    public data object DeleteConfirmed : ExpenseFormIntent
}

public sealed interface ExpenseFormDialog : ScreenDialog.FeatureDialog {
    public data object ConfirmDelete : ExpenseFormDialog
}

public sealed interface ExpenseFormEffect
