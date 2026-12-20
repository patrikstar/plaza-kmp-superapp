package io.github.patrikstar.plaza.feature.banking.presentation.history

/**
 * One account's header; its transactions come as paged [HistoryItem]s from `AccountHistoryViewModel.history`
 * (ADR-029), not in this state: a page list doesn't fit a data class compared on every update.
 */
public data class AccountHistoryUiState(
    val isLoading: Boolean = true,
    val accountName: String = "",
    val iban: String = "",
    val balance: String = "",
    val filter: HistoryFilter = HistoryFilter.All,
    val canTransfer: Boolean = false,
)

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
    ) : HistoryItem {
        override val key: String get() = id
    }
}

/** What the UI labels a transaction with. */
public enum class TransactionKindUi {
    CardPayment,
    Income,
    TransferIn,
    TransferOut,
}

public sealed interface AccountHistoryIntent {
    public data class FilterSelected(val filter: HistoryFilter) : AccountHistoryIntent

    public data object TransferClicked : AccountHistoryIntent

    public data object BackClicked : AccountHistoryIntent
}

public sealed interface AccountHistoryEffect
