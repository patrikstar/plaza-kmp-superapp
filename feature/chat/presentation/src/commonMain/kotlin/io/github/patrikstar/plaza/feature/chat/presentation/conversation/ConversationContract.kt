package io.github.patrikstar.plaza.feature.chat.presentation.conversation

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.chat.presentation.ChatDay
import io.github.patrikstar.plaza.feature.chat.presentation.MessageStatusUi
import io.github.patrikstar.plaza.feature.chat.presentation.MoneyUi

/**
 * The messages are paged separately (`ConversationViewModel.messages`).
 *
 * @property participants everyone but me; shown under a group's title.
 * @property typing names of the people writing right now.
 * @property draft what the text in the field is for; `null`: a plain new message.
 * @property menu open for one message; `null`: closed.
 * @property moneyForm the sheet to send or ask for money; `null`: closed.
 */
public data class ConversationUiState(
    val isLoading: Boolean = true,
    val title: String = "",
    val isGroup: Boolean = false,
    val participants: List<String> = emptyList(),
    val typing: List<String> = emptyList(),
    val isOnline: Boolean = true,
    val input: String = "",
    val draft: Draft? = null,
    val menu: MessageMenu? = null,
    val moneyForm: MoneyForm? = null,
) {
    val canSend: Boolean get() = !isLoading && input.isNotBlank()

    /** Between two people only: in a group it wouldn't be clear who pays. */
    val canUseMoney: Boolean get() = !isLoading && !isGroup
}

/** @property currencies codes to choose from. */
public data class MoneyForm(
    val amount: String = "",
    val currencyCode: String,
    val currencies: List<String>,
    val error: AmountInputError? = null,
)

/** The message shown above the field while I answer or change it. */
public sealed interface Draft {
    public val messageId: String
    public val text: String

    /** @property authorName `null`: I answer myself. */
    public data class Reply(
        override val messageId: String,
        val authorName: String?,
        override val text: String,
        val money: MoneyUi? = null,
    ) : Draft

    /** @property inputBefore what was being written; it comes back once the change is saved or dropped. */
    public data class Edit(
        override val messageId: String,
        override val text: String,
        val inputBefore: String,
    ) : Draft
}

/** What can be done with [message]. [reactions] is empty when it can't be reacted to. */
public data class MessageMenu(
    val message: ConversationItem.Message,
    val reactions: List<ReactionChoice>,
)

public data class ReactionChoice(val emoji: String, val isMine: Boolean)

/** @property authorName `null` for me. */
public data class QuoteUi(
    val authorName: String?,
    val text: String,
    val isDeleted: Boolean,
    val money: MoneyUi? = null,
)

public data class ReactionUi(val emoji: String, val count: Int, val isMine: Boolean)

/** A row of the conversation, newest first: a day's messages, then that day's header. [key] is stable for the list. */
public sealed interface ConversationItem {
    public val key: String

    public data class DayHeader(val day: ChatDay) : ConversationItem {
        override val key: String get() = "day-${day.year}-${day.month}-${day.day}"
    }

    /**
     * @property myStatus `null` when somebody else wrote it.
     * @property authorName `null` for me.
     * @property money shown instead of [text].
     */
    public data class Message(
        val id: String,
        val text: String,
        val myStatus: MessageStatusUi?,
        val authorName: String?,
        val hour: Int,
        val minute: Int,
        val isEdited: Boolean = false,
        val isDeleted: Boolean = false,
        val quote: QuoteUi? = null,
        val reactions: List<ReactionUi> = emptyList(),
        val canReply: Boolean = false,
        val canReact: Boolean = false,
        val canChange: Boolean = false,
        val money: MoneyUi? = null,
        val canPay: Boolean = false,
    ) : ConversationItem {
        override val key: String get() = id

        val isMine: Boolean get() = myStatus != null

        val hasMenu: Boolean get() = canReply || canReact || canChange
    }
}

public sealed interface ConversationIntent {
    /** The user sees the conversation, or no longer does (another screen, another app): only seen messages are read. */
    public data class VisibilityChanged(val isVisible: Boolean) : ConversationIntent

    public data class InputChanged(val text: String) : ConversationIntent

    public data object SendClicked : ConversationIntent

    /** Sends a failed message again. */
    public data class RetryClicked(val messageId: String) : ConversationIntent

    /** A long press: opens [ConversationUiState.menu]. */
    public data class MessageMenuOpened(val message: ConversationItem.Message) : ConversationIntent

    public data object MessageMenuDismissed : ConversationIntent

    /** Adds my reaction, replaces another one of mine, or takes the same one back. */
    public data class ReactionClicked(val message: ConversationItem.Message, val emoji: String) : ConversationIntent

    public data class ReplyClicked(val message: ConversationItem.Message) : ConversationIntent

    public data class EditClicked(val message: ConversationItem.Message) : ConversationIntent

    /** Asks first: opens [ConversationDialog.ConfirmDelete]. */
    public data class DeleteClicked(val messageId: String) : ConversationIntent

    /** The confirm button of [ConversationDialog.ConfirmDelete]; closes the dialog. */
    public data class DeleteConfirmed(val messageId: String) : ConversationIntent

    /** The answer becomes a plain message; a change is dropped. */
    public data object DraftCancelled : ConversationIntent

    /** The "+" next to the field: opens [ConversationUiState.moneyForm]. */
    public data object MoneyClicked : ConversationIntent

    public data object MoneyFormDismissed : ConversationIntent

    public data class MoneyAmountChanged(val text: String) : ConversationIntent

    public data class MoneyCurrencySelected(val code: String) : ConversationIntent

    /** Goes on in Banking. */
    public data object SendMoneyClicked : ConversationIntent

    public data object RequestMoneyClicked : ConversationIntent

    /** Pays what a message asks me for; goes on in Banking. */
    public data class PayClicked(val messageId: String) : ConversationIntent

    public data object BackClicked : ConversationIntent
}

public sealed interface ConversationDialog : ScreenDialog.FeatureDialog {
    public data class ConfirmDelete(val messageId: String) : ConversationDialog
}

public sealed interface ConversationEffect
