package io.github.patrikstar.plaza.feature.accounts.presentation.history

import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.formatSigned
import io.github.patrikstar.plaza.feature.accounts.api.BankTransaction
import io.github.patrikstar.plaza.feature.accounts.api.TransactionKind
import io.github.patrikstar.plaza.feature.accounts.api.TransactionStatus
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number

/**
 * The id under which Split knows what this line paid (ADR-054): the line of a card payment, or the payment to a person.
 * `null` for a line that isn't money I spent, or not yet.
 */
internal val BankTransaction.splitPaymentId: String?
    get() = when (kind) {
        TransactionKind.CardPayment -> id.value
        TransactionKind.PaymentOut -> paymentId?.takeIf { status == TransactionStatus.Completed }
        else -> null
    }

public fun BankTransaction.toItem(
    moneyFormatter: MoneyFormatter,
    isInSplit: Boolean = false,
): HistoryItem.Transaction = HistoryItem.Transaction(
    id = id.value,
    title = title,
    kind = kind.toUi(),
    amount = moneyFormatter.formatSigned(amount),
    isIncoming = amount.isPositive,
    cardLast4 = cardLast4,
    hour = occurredAt.hour,
    minute = occurredAt.minute,
    paymentId = paymentId,
    // On the debit line only: a refund line is its own story.
    paymentStatus = status?.takeIf { kind == TransactionKind.PaymentOut }?.toUi(),
    isInSplit = isInSplit,
)

public fun dayHeader(date: LocalDate, today: LocalDate): HistoryItem.DayHeader = HistoryItem.DayHeader(
    year = date.year,
    month = date.month.number,
    day = date.day,
    isToday = date == today,
    isYesterday = date == today.minus(1, DateTimeUnit.DAY),
)

private fun TransactionKind.toUi(): TransactionKindUi = when (this) {
    TransactionKind.CardPayment -> TransactionKindUi.CardPayment
    TransactionKind.Income -> TransactionKindUi.Income
    TransactionKind.WelcomeBonus -> TransactionKindUi.WelcomeBonus
    TransactionKind.TransferIn -> TransactionKindUi.TransferIn
    TransactionKind.TransferOut -> TransactionKindUi.TransferOut
    TransactionKind.PaymentOut -> TransactionKindUi.PaymentOut
    TransactionKind.PaymentIn -> TransactionKindUi.PaymentIn
    TransactionKind.Refund -> TransactionKindUi.Refund
    TransactionKind.Interest -> TransactionKindUi.Interest
    TransactionKind.LoanPayout -> TransactionKindUi.LoanPayout
    TransactionKind.LoanPayment -> TransactionKindUi.LoanPayment
}

private fun TransactionStatus.toUi(): TransactionStatusUi = when (this) {
    TransactionStatus.Pending -> TransactionStatusUi.Pending
    TransactionStatus.Completed -> TransactionStatusUi.Completed
    TransactionStatus.Rejected -> TransactionStatusUi.Rejected
}
