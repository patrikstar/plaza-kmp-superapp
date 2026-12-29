package io.github.patrikstar.plaza.feature.accounts.presentation.history

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError

/**
 * One account's header; its transactions come as paged [HistoryItem]s from `AccountHistoryViewModel.history`
 * (ADR-029), not in this state: a page list doesn't fit a data class compared on every update.
 *
 * While [isSearching] the history is also narrowed by [searchText], [period] and [amountRange]; closing the search
 * clears them. [filter] belongs to the history itself and stays.
 *
 * @property cardLast4 set when this is one card's payments: then it is no place for the account's balance, its transfers
 *   or the in / out filter.
 * @property cardName what the owner calls that card, `null` without a name.
 * @property iban empty for savings: nobody else can pay there.
 * @property savings set for open savings.
 * @property amountForm the open "Amount" sheet, `null` while it is closed.
 */
public data class AccountHistoryUiState(
    val isLoading: Boolean = true,
    val accountName: String = "",
    val iban: String = "",
    val balance: String = "",
    val cardLast4: String? = null,
    val cardName: String? = null,
    val filter: HistoryFilter = HistoryFilter.All,
    val canTransfer: Boolean = false,
    val canClose: Boolean = false,
    /** `null` for an open account. A closed one only has its history. */
    val closedOn: HistoryItem.DayHeader? = null,
    val isSearching: Boolean = false,
    val searchText: String = "",
    val period: PeriodUi? = null,
    val amountRange: AmountRangeUi? = null,
    val amountForm: AmountFormUi? = null,
    val savings: SavingsUi? = null,
) {
    /** The list may be empty because of what was asked for, not because the account has no history. */
    val isNarrowed: Boolean
        get() = filter != HistoryFilter.All || searchText.isNotBlank() || period != null || amountRange != null
}

/**
 * What savings earn (ADR-055): [rate] a year (`10%`), [earned] this month so far, formatted, and [paidOn], when the month's
 * interest comes.
 */
public data class SavingsUi(val rate: String, val earned: String, val paidOn: HistoryItem.DayHeader)

/** The days a search covers, both included. */
public data class PeriodUi(val from: DayUi, val to: DayUi)

/** [month] `1..12`; [epochDay] (days since 1970-01-01) is what date pickers count in. */
public data class DayUi(val epochDay: Long, val year: Int, val month: Int, val day: Int)

/** Formatted amounts; `null` for an open end, never both. */
public data class AmountRangeUi(val from: String?, val to: String?)

/**
 * The "Amount" sheet: [from] and [to] as typed, either may stay empty. [isReversed] when both are valid but "from" is
 * more than "to".
 */
public data class AmountFormUi(
    val from: String,
    val to: String,
    val currencyCode: String,
    val fromError: AmountInputError? = null,
    val toError: AmountInputError? = null,
    val isReversed: Boolean = false,
) {
    val canApply: Boolean get() = fromError == null && toError == null && !isReversed
}

public enum class HistoryFilter {
    All,
    MoneyIn,
    MoneyOut,
}

/** A row of the history list: a day's header, then that day's transactions. [key] is stable for the list. */
public sealed interface HistoryItem {
    public val key: String

    /** [month] `1..12`; [isToday] and [isYesterday] read better than a date. */
    public data class DayHeader(
        val year: Int,
        val month: Int,
        val day: Int,
        val isToday: Boolean,
        val isYesterday: Boolean,
    ) : HistoryItem {
        override val key: String get() = "day-$year-$month-$day"
    }

    /**
     * [amount] is formatted with its sign (`+₴ 62 000,00`, `−₴ 245,00`). [title] is the merchant, the payer, or the
     * other account of a transfer. [hour] and [minute] are local time.
     */
    public data class Transaction(
        val id: String,
        val title: String,
        val kind: TransactionKindUi,
        val amount: String,
        val isIncoming: Boolean,
        val cardLast4: String?,
        val hour: Int,
        val minute: Int,
        /** A payment to another person or its refund (ADR-030): the row opens the payment. */
        val paymentId: String? = null,
        /** Shown on the payment's own line while it isn't completed. */
        val paymentStatus: TransactionStatusUi? = null,
        /** The payment is an expense of a group in Split (ADR-054). */
        val isInSplit: Boolean = false,
    ) : HistoryItem {
        override val key: String get() = id
    }
}

/** What the UI labels a transaction with. */
public enum class TransactionKindUi {
    WelcomeBonus,
    CardPayment,
    Income,
    TransferIn,
    TransferOut,
    PaymentOut,
    PaymentIn,
    Refund,
    Interest,
    LoanPayout,
    LoanPayment,
}

/** Where the payment of a line is; why one was rejected is on the payment's own screen. */
public enum class TransactionStatusUi {
    Pending,
    Completed,
    Rejected,
}

/** A line of the ledger outside its account's history, with its [day]: there are no day headers there. */
public data class RecentTransaction(
    val day: HistoryItem.DayHeader,
    val transaction: HistoryItem.Transaction,
)

public sealed interface AccountHistoryIntent {
    public data class FilterSelected(val filter: HistoryFilter) : AccountHistoryIntent

    public data object SearchClicked : AccountHistoryIntent

    public data class SearchTextChanged(val text: String) : AccountHistoryIntent

    /** Days since 1970-01-01, both included. */
    public data class PeriodSelected(val fromEpochDay: Long, val toEpochDay: Long) : AccountHistoryIntent

    public data object PeriodCleared : AccountHistoryIntent

    public data object AmountClicked : AccountHistoryIntent

    public data class AmountFromChanged(val text: String) : AccountHistoryIntent

    public data class AmountToChanged(val text: String) : AccountHistoryIntent

    /** Both fields empty: any amount. */
    public data object AmountApplied : AccountHistoryIntent

    public data object AmountCleared : AccountHistoryIntent

    public data object AmountDismissed : AccountHistoryIntent

    public data object TransferClicked : AccountHistoryIntent

    /** Asks first, or says what is in the way ([AccountHistoryDialog]). */
    public data object CloseClicked : AccountHistoryIntent

    public data object CloseConfirmed : AccountHistoryIntent

    public data class PaymentClicked(val paymentId: String) : AccountHistoryIntent

    /** The line of a card payment. */
    public data class CardPaymentClicked(val transactionId: String) : AccountHistoryIntent

    /** Closes the search first, then the screen. */
    public data object BackClicked : AccountHistoryIntent
}

public sealed interface AccountHistoryDialog : ScreenDialog.FeatureDialog {
    public data class ConfirmClose(val accountName: String) : AccountHistoryDialog

    /** Savings needn't be empty: their money goes to the current account [toAccountName]. */
    public data class ConfirmCloseSavings(val accountName: String, val toAccountName: String) : AccountHistoryDialog

    /** The savings in this currency have to be closed first. */
    public data object SavingsOpen : AccountHistoryDialog

    /** A loan in this currency has to be paid back first. */
    public data object LoanOpen : AccountHistoryDialog

    /** The money has to leave the account first. */
    public data object NotEmpty : AccountHistoryDialog

    /** A payment is on its way, and its money may come back to the account. */
    public data object PaymentPending : AccountHistoryDialog
}

public sealed interface AccountHistoryEffect
