package io.github.patrikstar.plaza.feature.banking.presentation.history

import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.formatSigned
import io.github.patrikstar.plaza.feature.banking.domain.BankTransaction
import io.github.patrikstar.plaza.feature.banking.domain.PaymentStatus
import io.github.patrikstar.plaza.feature.banking.domain.TransactionKind
import io.github.patrikstar.plaza.feature.banking.presentation.payment.PaymentStatusUi
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number

internal fun BankTransaction.toItem(moneyFormatter: MoneyFormatter) = HistoryItem.Transaction(
    id = id.value,
    title = title,
    kind = kind.toUi(),
    amount = moneyFormatter.formatSigned(amount),
    isIncoming = amount.isPositive,
    cardLast4 = cardLast4,
    hour = occurredAt.hour,
    minute = occurredAt.minute,
    paymentId = paymentId?.value,
    // On the debit line only: a refund line is its own story.
    paymentStatus = paymentStatus?.takeIf { kind == TransactionKind.PaymentOut }?.toUi(),
)

internal fun dayHeader(date: LocalDate, today: LocalDate) = HistoryItem.DayHeader(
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
}

/** A rejected payment's line says so; its reason is on the payment's screen. */
private fun PaymentStatus.toUi(): PaymentStatusUi = when (this) {
    PaymentStatus.Pending -> PaymentStatusUi.Pending
    PaymentStatus.Completed -> PaymentStatusUi.Completed
    PaymentStatus.Rejected -> PaymentStatusUi.RejectedAccountClosed
}
