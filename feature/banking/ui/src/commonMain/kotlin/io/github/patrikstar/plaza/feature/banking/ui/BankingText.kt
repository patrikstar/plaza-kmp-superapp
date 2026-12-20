package io.github.patrikstar.plaza.feature.banking.ui

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.banking.presentation.CardFace
import io.github.patrikstar.plaza.feature.banking.presentation.history.HistoryItem
import io.github.patrikstar.plaza.feature.banking.presentation.history.TransactionKindUi
import io.github.patrikstar.plaza.feature.banking.presentation.payment.LocalTimeUi
import io.github.patrikstar.plaza.feature.banking.presentation.payment.PaymentStatusUi
import io.github.patrikstar.plaza.feature.banking.ui.resources.Res
import io.github.patrikstar.plaza.feature.banking.ui.resources.amount_error_fraction
import io.github.patrikstar.plaza.feature.banking.ui.resources.amount_error_invalid
import io.github.patrikstar.plaza.feature.banking.ui.resources.amount_error_not_positive
import io.github.patrikstar.plaza.feature.banking.ui.resources.amount_error_required
import io.github.patrikstar.plaza.feature.banking.ui.resources.amount_error_too_large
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
import io.github.patrikstar.plaza.feature.banking.ui.resources.kind_payment_out
import io.github.patrikstar.plaza.feature.banking.ui.resources.kind_refund
import io.github.patrikstar.plaza.feature.banking.ui.resources.kind_transfer_in
import io.github.patrikstar.plaza.feature.banking.ui.resources.kind_transfer_out
import io.github.patrikstar.plaza.feature.banking.ui.resources.months_in_date
import io.github.patrikstar.plaza.feature.banking.ui.resources.payment_status_completed
import io.github.patrikstar.plaza.feature.banking.ui.resources.payment_status_pending
import io.github.patrikstar.plaza.feature.banking.ui.resources.payment_status_rejected
import org.jetbrains.compose.resources.stringArrayResource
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
    else -> stringResource(
        Res.string.date_long,
        header.day,
        stringArrayResource(Res.array.months_in_date)[header.month - 1],
        header.year,
    )
}

/** "Card 4821 · 14:05", "Income · 09:00", "Payment · Processing · 14:05". */
@Composable
internal fun transactionSubtitle(item: HistoryItem.Transaction): String {
    val kind = when (item.kind) {
        TransactionKindUi.CardPayment -> stringResource(Res.string.kind_card_payment, item.cardLast4.orEmpty())
        TransactionKindUi.Income -> stringResource(Res.string.kind_income)
        TransactionKindUi.TransferIn -> stringResource(Res.string.kind_transfer_in)
        TransactionKindUi.TransferOut -> stringResource(Res.string.kind_transfer_out)
        TransactionKindUi.PaymentOut -> stringResource(Res.string.kind_payment_out)
        TransactionKindUi.Refund -> stringResource(Res.string.kind_refund)
    }
    val time = clockTime(item.hour, item.minute)
    // A completed payment reads like any other line; only one still on its way, or bounced, says so.
    val status = item.paymentStatus?.takeIf { it != PaymentStatusUi.Completed }
        ?: return stringResource(Res.string.history_row_subtitle, kind, time)
    return stringResource(Res.string.history_row_status_subtitle, kind, paymentStatusText(status), time)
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
    stringResource(
        Res.string.date_long,
        time.day,
        stringArrayResource(Res.array.months_in_date)[time.month - 1],
        time.year,
    ),
    clockTime(time.hour, time.minute),
)

/** 24-hour `14:05`: the format both of the app's languages use. */
private fun clockTime(hour: Int, minute: Int): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

@Composable
internal fun amountErrorText(error: AmountInputError): String = when (error) {
    AmountInputError.Required -> stringResource(Res.string.amount_error_required)
    AmountInputError.InvalidFormat -> stringResource(Res.string.amount_error_invalid)
    AmountInputError.TooManyFractionDigits -> stringResource(Res.string.amount_error_fraction)
    AmountInputError.NotPositive -> stringResource(Res.string.amount_error_not_positive)
    AmountInputError.TooLarge -> stringResource(Res.string.amount_error_too_large)
}
