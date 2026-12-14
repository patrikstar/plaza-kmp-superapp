package io.github.patrikstar.plaza.feature.split.presentation.addexpense

import io.github.patrikstar.plaza.core.presentation.format.AmountInputError

/**
 * Add expense form contract (ADR-005, ADR-018). Plain types only, so it maps cleanly to Swift (ADR-006).
 * No UI copy: errors are enums with ADR-009 codes, the UI localizes them.
 * Saving shows the blocking loading overlay and, on failure, an error dialog — the ViewModel's `overlays` (ADR-017).
 *
 * Errors are shown only after the user touched the field (or tried to save), so an empty form doesn't open in red;
 * [canSave] reflects the real validity from the start.
 */
public data class AddExpenseUiState(
    /** Members are loading: the form shows a skeleton. */
    val isLoading: Boolean = true,
    /** The group doesn't exist (deleted elsewhere). Nothing to add an expense to. */
    val isNotFound: Boolean = false,
    /** What the user typed, untrimmed. */
    val title: String = "",
    val titleError: TitleError? = null,
    /** Limit for [TitleError.TooLong], for the UI's message. */
    val titleMaxLength: Int = TITLE_MAX_LENGTH,
    /** What the user typed: "1 234,50", "12.5"… Parsed with `AmountParser`. */
    val amount: String = "",
    val amountError: AmountInputError? = null,
    /** ISO 4217 code of the group's currency, shown next to the amount field. */
    val currencyCode: String = "",
    /** Every group member, me first, then by name. Each is a payer option and a participant toggle. */
    val members: List<ParticipantItem> = emptyList(),
    /** Id of the member who paid. Exactly one; defaults to me. */
    val payerId: String = "",
    val participantsError: ParticipantsError? = null,
    /** All fields valid and nothing is being saved: the Save button is enabled. */
    val canSave: Boolean = false,
) {
    public companion object {
        public const val TITLE_MAX_LENGTH: Int = 60
    }
}

/** [isMe]: the UI shows a localized "You" instead of [name]. [isParticipant]: takes part in the equal split. */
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
    /** Nobody to split the expense between. */
    NoneSelected("validation.required"),
}

public sealed interface AddExpenseIntent {
    public data class TitleChanged(val title: String) : AddExpenseIntent
    public data class AmountChanged(val amount: String) : AddExpenseIntent
    public data class PayerSelected(val memberId: String) : AddExpenseIntent
    public data class ParticipantToggled(val memberId: String) : AddExpenseIntent
    public data object SaveClicked : AddExpenseIntent

    /** The sheet's Cancel / close button. Swipe-down and system back are handled by the platform + Navigator. */
    public data object CloseClicked : AddExpenseIntent
}

/** No one-off effects: success closes the sheet through the Navigator, failures are overlay dialogs. */
public sealed interface AddExpenseEffect
