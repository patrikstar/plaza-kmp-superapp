package io.github.patrikstar.plaza.feature.banking.ui

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTint
import io.github.patrikstar.plaza.feature.banking.presentation.CardFace
import io.github.patrikstar.plaza.feature.banking.presentation.history.AmountRangeUi
import io.github.patrikstar.plaza.feature.banking.presentation.history.HistoryItem
import io.github.patrikstar.plaza.feature.banking.presentation.history.PeriodUi
import io.github.patrikstar.plaza.feature.banking.presentation.history.TransactionKindUi
import io.github.patrikstar.plaza.feature.banking.presentation.overview.RecentTransaction
import io.github.patrikstar.plaza.feature.banking.presentation.payment.LocalTimeUi
import io.github.patrikstar.plaza.feature.banking.presentation.payment.PaymentStatusUi
import io.github.patrikstar.plaza.feature.banking.ui.resources.Res
import io.github.patrikstar.plaza.feature.banking.ui.resources.card_accessibility
import io.github.patrikstar.plaza.feature.banking.ui.resources.card_accessibility_frozen
import io.github.patrikstar.plaza.feature.banking.ui.resources.card_network_mastercard
import io.github.patrikstar.plaza.feature.banking.ui.resources.card_network_visa
import io.github.patrikstar.plaza.feature.banking.ui.resources.date_long
import io.github.patrikstar.plaza.feature.banking.ui.resources.date_time
import io.github.patrikstar.plaza.feature.banking.ui.resources.date_today
import io.github.patrikstar.plaza.feature.banking.ui.resources.date_yesterday
import io.github.patrikstar.plaza.feature.banking.ui.resources.history_row_status_subtitle
import io.github.patrikstar.plaza.feature.banking.ui.resources.history_row_subtitle
import io.github.patrikstar.plaza.feature.banking.ui.resources.kind_card_payment
import io.github.patrikstar.plaza.feature.banking.ui.resources.kind_income
import io.github.patrikstar.plaza.feature.banking.ui.resources.kind_payment_in
import io.github.patrikstar.plaza.feature.banking.ui.resources.kind_payment_out
import io.github.patrikstar.plaza.feature.banking.ui.resources.kind_refund
import io.github.patrikstar.plaza.feature.banking.ui.resources.kind_transfer_in
import io.github.patrikstar.plaza.feature.banking.ui.resources.kind_transfer_out
import io.github.patrikstar.plaza.feature.banking.ui.resources.kind_welcome_bonus
import io.github.patrikstar.plaza.feature.banking.ui.resources.payment_status_completed
import io.github.patrikstar.plaza.feature.banking.ui.resources.payment_status_pending
import io.github.patrikstar.plaza.feature.banking.ui.resources.payment_status_rejected
import io.github.patrikstar.plaza.feature.banking.ui.resources.search_range
import io.github.patrikstar.plaza.feature.banking.ui.resources.search_range_from
import io.github.patrikstar.plaza.feature.banking.ui.resources.search_range_to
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
internal fun cardAccessibilityLabel(face: CardFace): String = stringResource(
    if (face.isFrozen) Res.string.card_accessibility_frozen else Res.string.card_accessibility,
    networkName(face.networkKey),
    // Masked or shown, the number ends with the last four digits.
    face.number.takeLast(LAST_DIGITS),
)

private const val LAST_DIGITS = 4

/** "Today", "Yesterday", or "18 December 2026" in the user's language. */
@Composable
internal fun dayHeaderText(header: HistoryItem.DayHeader): String = when {
    header.isToday -> stringResource(Res.string.date_today)
    header.isYesterday -> stringResource(Res.string.date_yesterday)
    else -> longDate(header.day, header.month, header.year)
}

/** "18 December 2026" in the user's language. */
@Composable
private fun longDate(day: Int, month: Int, year: Int): String =
    stringResource(Res.string.date_long, day, PlazaStrings.monthInDate(month), year)

/** "1 December 2026 – 5 December 2026", or the one day it covers. */
@Composable
internal fun periodText(period: PeriodUi): String {
    val from = longDate(period.from.day, period.from.month, period.from.year)
    if (period.from == period.to) return from
    return stringResource(Res.string.search_range, from, longDate(period.to.day, period.to.month, period.to.year))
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

/** "Card 4821 · 14:05", "Income · 09:00", "Payment · Processing · 14:05". */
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
    }
    val time = clockTime(item.hour, item.minute)
    // A completed payment reads like any other line; only one still on its way, or bounced, says so.
    val status = item.paymentStatus?.takeIf { it != PaymentStatusUi.Completed }
        ?: return stringResource(Res.string.history_row_subtitle, kind, time)
    return stringResource(Res.string.history_row_status_subtitle, kind, paymentStatusText(status), time)
}

/** "Yesterday, 18:29", and first the status of a payment still on its way: a line outside its account's history. */
@Composable
internal fun recentSubtitle(recent: RecentTransaction): String {
    val item = recent.transaction
    val time = stringResource(Res.string.date_time, dayHeaderText(recent.day), clockTime(item.hour, item.minute))
    val status = item.paymentStatus?.takeIf { it != PaymentStatusUi.Completed } ?: return time
    return stringResource(Res.string.history_row_subtitle, paymentStatusText(status), time)
}

@Composable
internal fun paymentStatusText(status: PaymentStatusUi): String = stringResource(
    when (status) {
        PaymentStatusUi.Pending -> Res.string.payment_status_pending
        PaymentStatusUi.Completed -> Res.string.payment_status_completed
        PaymentStatusUi.RejectedAccountClosed -> Res.string.payment_status_rejected
    },
)

/** "18 December 2026, 14:05" in the user's language. */
@Composable
internal fun dateTimeText(time: LocalTimeUi): String = stringResource(
    Res.string.date_time,
    longDate(time.day, time.month, time.year),
    clockTime(time.hour, time.minute),
)

/** 24-hour `14:05`: the format both of the app's languages use. */
private fun clockTime(hour: Int, minute: Int): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

/** The sign for a small tile; a currency from a newer app version shows its code's first letter. */
internal fun currencySymbol(currencyCode: String): String = when (currencyCode) {
    "UAH" -> "₴"
    "EUR" -> "€"
    "USD" -> "$"
    else -> currencyCode.take(1)
}

internal fun currencyTint(currencyCode: String): PlazaTint = when (currencyCode) {
    "UAH" -> PlazaTint.Indigo
    "EUR" -> PlazaTint.Coral
    "USD" -> PlazaTint.Mint
    else -> PlazaTint.of(currencyCode)
}
