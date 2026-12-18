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
    val canSave: Boolean = false,
) {
    public companion object {
        public const val TITLE_MAX_LENGTH: Int = 60
    }
}

/** [isMe]: the UI shows a localized "You" instead of [name]. */
public data class ParticipantItem(
    val id: String,
    val name: String,
    val isMe: Boolean,
    val isParticipant: Boolean,
)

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
