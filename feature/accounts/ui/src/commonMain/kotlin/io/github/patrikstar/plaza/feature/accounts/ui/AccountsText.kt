package io.github.patrikstar.plaza.feature.accounts.ui

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.presentation.format.clockTime
import io.github.patrikstar.plaza.feature.accounts.presentation.CardFace
import io.github.patrikstar.plaza.feature.accounts.presentation.history.AmountRangeUi
import io.github.patrikstar.plaza.feature.accounts.presentation.history.HistoryItem
import io.github.patrikstar.plaza.feature.accounts.presentation.history.PeriodUi
import io.github.patrikstar.plaza.feature.accounts.presentation.history.RecentTransaction
import io.github.patrikstar.plaza.feature.accounts.presentation.history.TransactionKindUi
import io.github.patrikstar.plaza.feature.accounts.presentation.history.TransactionStatusUi
import io.github.patrikstar.plaza.feature.accounts.ui.resources.Res
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_accessibility
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_accessibility_frozen
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_network_mastercard
import io.github.patrikstar.plaza.feature.accounts.ui.resources.card_network_visa
import io.github.patrikstar.plaza.feature.accounts.ui.resources.date_time
import io.github.patrikstar.plaza.feature.accounts.ui.resources.date_today
import io.github.patrikstar.plaza.feature.accounts.ui.resources.date_yesterday
import io.github.patrikstar.plaza.feature.accounts.ui.resources.history_row_status_subtitle
import io.github.patrikstar.plaza.feature.accounts.ui.resources.history_row_subtitle
import io.github.patrikstar.plaza.feature.accounts.ui.resources.in_split
import io.github.patrikstar.plaza.feature.accounts.ui.resources.kind_card_payment
import io.github.patrikstar.plaza.feature.accounts.ui.resources.kind_income
import io.github.patrikstar.plaza.feature.accounts.ui.resources.kind_interest
import io.github.patrikstar.plaza.feature.accounts.ui.resources.kind_loan_payment
import io.github.patrikstar.plaza.feature.accounts.ui.resources.kind_loan_payout
import io.github.patrikstar.plaza.feature.accounts.ui.resources.kind_payment_in
import io.github.patrikstar.plaza.feature.accounts.ui.resources.kind_payment_out
import io.github.patrikstar.plaza.feature.accounts.ui.resources.kind_refund
import io.github.patrikstar.plaza.feature.accounts.ui.resources.kind_transfer_in
import io.github.patrikstar.plaza.feature.accounts.ui.resources.kind_transfer_out
import io.github.patrikstar.plaza.feature.accounts.ui.resources.kind_welcome_bonus
import io.github.patrikstar.plaza.feature.accounts.ui.resources.payment_status_completed
import io.github.patrikstar.plaza.feature.accounts.ui.resources.payment_status_pending
import io.github.patrikstar.plaza.feature.accounts.ui.resources.payment_status_rejected
import io.github.patrikstar.plaza.feature.accounts.ui.resources.search_range
import io.github.patrikstar.plaza.feature.accounts.ui.resources.search_range_from
import io.github.patrikstar.plaza.feature.accounts.ui.resources.search_range_to
import org.jetbrains.compose.resources.stringResource

/** The network's name as printed on the card; a network from a newer app version shows its key. */
@Composable
internal fun networkName(networkKey: String): String = when (networkKey) {
    "visa" -> stringResource(Res.string.card_network_visa)
    "mastercard" -> stringResource(Res.string.card_network_mastercard)
    else -> networkKey
}

/** What a screen reader says for a card: never the full number, even while it is shown. */
@Composable
internal fun cardAccessibilityLabel(face: CardFace): String {
    val card = stringResource(
        if (face.isFrozen) Res.string.card_accessibility_frozen else Res.string.card_accessibility,
        networkName(face.networkKey),
        // Masked or shown, the number ends with the last four digits.
        face.number.takeLast(LAST_DIGITS),
    )
    return face.name?.let { "$it, $card" } ?: card
}

private const val LAST_DIGITS = 4

/** "Today", "Yesterday", or "18 December 2026" in the user's language. */
@Composable
internal fun dayHeaderText(header: HistoryItem.DayHeader): String = when {
    header.isToday -> stringResource(Res.string.date_today)
    header.isYesterday -> stringResource(Res.string.date_yesterday)
    else -> PlazaStrings.longDate(header.day, header.month, header.year)
}

/** "1 December 2026 – 5 December 2026", or the one day it covers. */
@Composable
internal fun periodText(period: PeriodUi): String {
    val from = PlazaStrings.longDate(period.from.day, period.from.month, period.from.year)
    if (period.from == period.to) return from
    return stringResource(
        Res.string.search_range,
        from,
        PlazaStrings.longDate(period.to.day, period.to.month, period.to.year),
    )
}

/** "₴ 200,00 – ₴ 300,00", "From ₴ 200,00", "Up to ₴ 300,00". */
@Composable
internal fun amountRangeText(range: AmountRangeUi): String {
    val from = range.from
    val to = range.to
    return when {
        from != null && to != null -> stringResource(Res.string.search_range, from, to)
        from != null -> stringResource(Res.string.search_range_from, from)
        else -> stringResource(Res.string.search_range_to, to.orEmpty())
    }
}

/** "Card 4821 · 14:05", "Income · 09:00", "Payment · Processing · 14:05", "Card 4821 · In Split · 14:05". */
@Composable
internal fun transactionSubtitle(item: HistoryItem.Transaction): String {
    val kind = when (item.kind) {
        TransactionKindUi.CardPayment -> stringResource(Res.string.kind_card_payment, item.cardLast4.orEmpty())
        TransactionKindUi.Income -> stringResource(Res.string.kind_income)
        TransactionKindUi.WelcomeBonus -> stringResource(Res.string.kind_welcome_bonus)
        TransactionKindUi.TransferIn -> stringResource(Res.string.kind_transfer_in)
        TransactionKindUi.TransferOut -> stringResource(Res.string.kind_transfer_out)
        TransactionKindUi.PaymentOut -> stringResource(Res.string.kind_payment_out)
        TransactionKindUi.PaymentIn -> stringResource(Res.string.kind_payment_in)
        TransactionKindUi.Refund -> stringResource(Res.string.kind_refund)
        TransactionKindUi.Interest -> stringResource(Res.string.kind_interest)
        TransactionKindUi.LoanPayout -> stringResource(Res.string.kind_loan_payout)
        TransactionKindUi.LoanPayment -> stringResource(Res.string.kind_loan_payment)
    }
    val time = clockTime(item.hour, item.minute)
    if (item.isInSplit) {
        return stringResource(Res.string.history_row_status_subtitle, kind, stringResource(Res.string.in_split), time)
    }
    // A completed payment reads like any other line; only one still on its way, or bounced, says so.
    val status = item.paymentStatus?.takeIf { it != TransactionStatusUi.Completed }
        ?: return stringResource(Res.string.history_row_subtitle, kind, time)
    return stringResource(Res.string.history_row_status_subtitle, kind, statusText(status), time)
}

/** "Yesterday, 18:29", and first the status of a payment still on its way: a line outside its account's history. */
@Composable
internal fun recentSubtitle(recent: RecentTransaction): String {
    val item = recent.transaction
    val time = stringResource(Res.string.date_time, dayHeaderText(recent.day), clockTime(item.hour, item.minute))
    val status = item.paymentStatus?.takeIf { it != TransactionStatusUi.Completed } ?: return time
    return stringResource(Res.string.history_row_subtitle, statusText(status), time)
}

@Composable
private fun statusText(status: TransactionStatusUi): String = stringResource(
    when (status) {
        TransactionStatusUi.Pending -> Res.string.payment_status_pending
        TransactionStatusUi.Completed -> Res.string.payment_status_completed
        TransactionStatusUi.Rejected -> Res.string.payment_status_rejected
    },
)
