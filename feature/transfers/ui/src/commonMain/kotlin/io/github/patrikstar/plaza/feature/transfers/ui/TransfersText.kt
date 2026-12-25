package io.github.patrikstar.plaza.feature.transfers.ui

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.feature.transfers.presentation.payment.LocalTimeUi
import io.github.patrikstar.plaza.feature.transfers.presentation.payment.PaymentStatusUi
import io.github.patrikstar.plaza.feature.transfers.ui.resources.Res
import io.github.patrikstar.plaza.feature.transfers.ui.resources.date_long
import io.github.patrikstar.plaza.feature.transfers.ui.resources.date_time
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_status_completed
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_status_held
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_status_pending
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_status_rejected
import io.github.patrikstar.plaza.feature.transfers.ui.resources.payment_status_returned
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun paymentStatusText(status: PaymentStatusUi): String = stringResource(
    when (status) {
        PaymentStatusUi.Pending -> Res.string.payment_status_pending
        PaymentStatusUi.Held -> Res.string.payment_status_held
        PaymentStatusUi.Completed -> Res.string.payment_status_completed
        PaymentStatusUi.RejectedAccountClosed -> Res.string.payment_status_rejected
        PaymentStatusUi.Returned -> Res.string.payment_status_returned
    },
)

/** "18 December 2026, 14:05" in the user's language; 24-hour, as both of the app's languages write it. */
@Composable
internal fun dateTimeText(time: LocalTimeUi): String = stringResource(
    Res.string.date_time,
    stringResource(Res.string.date_long, time.day, PlazaStrings.monthInDate(time.month), time.year),
    "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}",
)
